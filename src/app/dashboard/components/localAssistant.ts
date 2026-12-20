"use client";

import { COMMAND_HELP, resolveLocalTaskMetadataUpdates, resolveWeekdayDate, taskReference, type LocalCommand, type TaskCommand } from "@/lib/assistant/localCommands";
import { dayKey, dayStart, daysBetween } from "@/lib/dates";
import { formatProgressSummary } from "@/lib/gamification";
import { formatPendingSyncSummary } from "@/lib/assistant/syncStatus";
import { findOfflineTaskTitleCandidates, formatOfflineTaskDetails, formatTaskScheduleDetails, recommendNextOfflineTask, searchOfflineTasks } from "@/lib/assistant/localTaskSearch";
import { describeLocalMutation } from "@/lib/assistant/mutationOutcome";
import { getOfflineSnapshot, getSyncStatus, synchronizeNow } from "@/lib/offline/syncEngine";
import { getOutbox } from "@/lib/offline/db";
import { completeTask, createAndUpdateTasks, createTask, createTasks, deleteTask, getActiveOfflineUserId, setHabitOccurrenceSkipped, uncompleteTask, updateTask, updateTasks } from "./taskApi";

export type DeleteProposal = { taskId: string; title: string; version: number; expiresAt: number };
export type TaskChoice = { taskId: string; title: string; label: string; version: number };
export type LocalReferences = { userId: string; expiresAt: number; results: Array<{ taskId: string; title: string; version: number }> };
export type FollowUpOffer = { label: string; command: LocalCommand };
type Reply = { text: string; deleteProposal?: DeleteProposal; taskId?: string; taskIds?: string[]; choices?: TaskChoice[]; command?: TaskCommand;
  references?: LocalReferences;
  needsOnlineResolution?: boolean;
  offer?: FollowUpOffer; reason?: string };
type TaskRecord = Record<string, unknown> & { id: string; title: string; version: number; venue?: unknown; plannedStartTime?: unknown; plannedEndTime?: unknown };

function isTask(row: Record<string, unknown>): row is TaskRecord {
  return typeof row.id === "string" && typeof row.title === "string" && typeof row.version === "number";
}

function normalized(value: string) {
  return value.normalize("NFKC").toLowerCase().trim().replace(/\s+/g, " ");
}

function dateKey(value: unknown) {
  const date = new Date(String(value ?? ""));
  return Number.isNaN(date.getTime()) ? null : dayKey(date);
}

function dueTime(value: unknown) {
  const time = new Date(String(value ?? "")).getTime();
  return Number.isFinite(time) ? time : Infinity;
}

const reviewSync = "The change needs attention. Open the sync indicator to review it.";

function syncFailureExplanation(code: string | null) {
  switch (code) {
    case "NETWORK": return "GitGud could not reach the server.";
    case "AUTHENTICATION": return "Your sign-in may need to be refreshed.";
    case "ACCESS_DENIED": return "The server denied this account’s sync request.";
    case "TEMPORARY_SERVER": return "The server is temporarily unavailable.";
    case "SERVER_REJECTED": return "The server rejected the sync request.";
    case "INVALID_RESPONSE": return "The server returned invalid sync data.";
    case "LOCAL_STORAGE": return "This device could not read or write its offline sync data.";
    case "UNKNOWN": return "GitGud could not determine why sync failed.";
    default: return null;
  }
}

function referencesFor(userId: string, tasks: TaskRecord[]): LocalReferences {
  return { userId, expiresAt: Date.now() + 5 * 60_000,
    results: tasks.slice(0, 8).map(task => ({ taskId: task.id, title: task.title, version: task.version })) };
}

export function referencesFromTaskSearchResults(userId: string, toolResults: unknown[], now = Date.now()): LocalReferences | undefined {
  type SearchResult = { rows: unknown[] } | { invalid: true };
  const searches: SearchResult[] = toolResults.flatMap<SearchResult>(value => {
    if (!value || typeof value !== "object" || Array.isArray(value)) return [];
    const entry = value as Record<string, unknown>;
    if (entry.tool !== "search_tasks" || entry.ok !== true || !entry.result || typeof entry.result !== "object" || Array.isArray(entry.result)) return [];
    const rows = (entry.result as Record<string, unknown>).tasks;
    return Array.isArray(rows) ? [{ rows }] : [{ invalid: true }];
  });
  if (!searches.length || searches.some(search => "invalid" in search)) return undefined;
  const byId = new Map<string, LocalReferences["results"][number]>();
  for (const search of searches) {
    if (!("rows" in search)) continue;
    for (const value of search.rows) {
      if (!value || typeof value !== "object" || Array.isArray(value)) return undefined;
      const row = value as Record<string, unknown>;
      if (typeof row.id !== "string" || !row.id.trim() || typeof row.title !== "string" || !row.title.trim() ||
        !Number.isSafeInteger(row.version) || Number(row.version) < 0) return undefined;
      const task = { taskId: row.id, title: row.title, version: Number(row.version) };
      const existing = byId.get(task.taskId);
      if (existing && (existing.title !== task.title || existing.version !== task.version)) return undefined;
      byId.set(task.taskId, task);
    }
  }
  const results = [...byId.values()].slice(0, 8);
  return results.length ? { userId, expiresAt: now + 5 * 60_000, results } : undefined;
}

export async function runLocalTaskCommand(userId: string, command: LocalCommand, selectedId?: string, choice?: TaskChoice,
  references?: LocalReferences): Promise<Reply> {
  if (command.kind === "clarifyInventory") return { text: command.prompt };
  if (command.kind === "greet") return { text: "Hey! Want to see what’s on your plate today?",
    offer: { label: "Show tasks for today", command: { kind: "list", list: "today" } } };
  if (command.kind === "thanks") return { text: "Anytime. I’m here if you want to tackle the next thing." };
  if (command.kind === "help") return { text: COMMAND_HELP };
  const snapshot = await getOfflineSnapshot(userId);
  if (getActiveOfflineUserId() !== userId || snapshot.userProfile?.id !== userId) {
    return { text: "Open your synced GitGud account to use task commands." };
  }
  const now = new Date();
  const today = dayKey(now);
  const tomorrow = dayStart(now);
  tomorrow.setDate(tomorrow.getDate() + 1);
  const tasks = snapshot.tasks.filter(isTask);
  const templateInstances = new Set(tasks.filter(task => dateKey(task.scheduledDate) === today).map(task => task.templateId));
  const activeTasks = tasks.filter(task => task.type !== "WEEKLY" || !templateInstances.has(task.id));
  if (command.kind === "syncStatus") {
    const [status, outbox] = await Promise.all([getSyncStatus(userId), getOutbox(userId)]);
    const text = formatPendingSyncSummary(outbox, tasks);
    const failure = syncFailureExplanation(status.lastFailureCode);
    if (failure) return { text: `${outbox.length ? text : "There are no queued task changes."} ${failure} Tap the sync indicator to retry.` };
    return { text: outbox.length === 0 && status.state !== "synced" ?
      `There are no queued task changes. Sync status: ${status.state.replaceAll("_", " ")}.` : text };
  }
  if (command.kind === "retrySync") {
    if (typeof navigator !== "undefined" && !navigator.onLine) return { text: "This device is offline. Your changes remain saved here; reconnect, then ask me to sync again." };
    const before = await getSyncStatus(userId);
    if (before.conflicts.length) return { text: `${before.conflicts.length} queued change${before.conflicts.length === 1 ? " needs" : "s need"} review in the sync panel. I left conflicted or rejected changes untouched.` };
    if (before.pendingCount === 0) return { text: "There are no queued changes to sync; this device is up to date." };
    try {
      await synchronizeNow(userId);
      if (getActiveOfflineUserId() !== userId) return { text: "The active account changed before sync finished. Open the sync panel to check the current account." };
      const after = await getSyncStatus(userId);
      if (after.state === "synced") return { text: "Your queued changes have synced." };
      if (after.conflicts.length) return { text: `${after.conflicts.length} queued change${after.conflicts.length === 1 ? " needs" : "s need"} review in the sync panel. I did not retry those conflicts.` };
      return { text: `${after.pendingCount} change${after.pendingCount === 1 ? " is" : "s are"} still waiting to sync. Check the sync panel for its current status.` };
    } catch {
      return { text: "I couldn’t finish syncing. Your local changes are still saved; check the sync panel before trying again." };
    }
  }
  if (command.kind === "progress") {
    const sync = await getSyncStatus(userId);
    return { text: formatProgressSummary({
      xp: Number(snapshot.userProfile.xp ?? 0), coins: Number(snapshot.userProfile.coins ?? 0),
      streakDays: Number(snapshot.userProfile.streakDays ?? 0), synced: sync.state === "synced",
    }) };
  }
  if (command.kind === "next") {
    const recommendation = recommendNextOfflineTask(activeTasks, now);
    if (!recommendation) return { text: "Nothing is scheduled for today or overdue. Want to check upcoming tasks or your backlog?",
      offer: { label: "Show my backlog", command: { kind: "list", list: "backlog" } } };
    const { task, reason: reasonCode } = recommendation;
    const reason = reasonCode === "overdue" ? "It’s overdue" : reasonCode === "scheduled-today" ? "It’s scheduled for today" :
      reasonCode === "upcoming" ? "It’s your next scheduled task" : "Your next task is in the backlog";
    return { text: `I’d start with “${task.title}”. ${reason}.`, taskId: task.id, references: referencesFor(userId, [task]),
      reason: `I considered its schedule, deadline and priority. “${task.title}” came out on top.` };
  }
  if (command.kind === "list") {
    const date = command.list === "tomorrow" ? tomorrow : new Date(now);
    if (command.list === "weekday") {
      date.setTime(resolveWeekdayDate(date, command.weekday, command.nextWeek).getTime());
    }
    const status = await getSyncStatus(userId);
    if (getActiveOfflineUserId() !== userId) return { text: "Your account changed. Ask again in the active account." };
    const note = status.conflicts.length ? "Local view includes unresolved sync conflicts." :
      status.pendingCount ? "Includes local changes waiting to sync." :
      !status.lastSyncAt || status.state !== "synced" || Date.now() - Date.parse(status.lastSyncAt) > 60_000
        ? "Showing cached data. Recent changes may be missing." : "";
    const listedDay = dayKey(date);
    const listedTemplates = new Set(tasks.filter(task => dateKey(task.scheduledDate) === listedDay).map(task => task.templateId));
    const pending = tasks.filter(task => task.isSkipped !== true && task.isCompleted !== true && (task.type !== "WEEKLY" || !listedTemplates.has(task.id)));
    const matches = command.list === "habits" ? tasks.filter(task => task.type === "WEEKLY" && task.isCompleted !== true) : pending.filter(task => {
      if (command.list === "all") return true;
      if (command.list === "backlog") return task.type === "BACKLOG";
      const scheduled = dateKey(task.scheduledDate);
      if (command.list === "overdue") {
        return task.type !== "WEEKLY" && (Math.min(dueTime(task.deadline), dueTime(task.deadlineTime)) < now.getTime() ||
          (scheduled !== null && scheduled < today));
      }
      return task.type === "WEEKLY" ? String(task.repeatDays ?? "").split(",").includes(String(date.getDay())) :
        scheduled === listedDay || dateKey(task.deadline) === listedDay || dateKey(task.deadlineTime) === listedDay;
    });
    const dayLabel = command.list === "weekday" ?
      `${["Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"][command.weekday]}${command.nextWeek ? " next week" : ""}` :
      command.list === "tomorrow" ? "tomorrow" : command.list === "today" ? "today" : null;
    if (!matches.length && note) return { text: `No open entries found locally${dayLabel ? ` for ${dayLabel}` : ""}. ${note}` };
    if (!matches.length) return { text: dayLabel ? `You’re clear for ${dayLabel}. Want to check another day or your backlog?` : "You’re clear here. Want to check another day or your backlog?" };
    const isHabitList = command.list === "habits";
    const visibleMatches = matches.slice(0, 8);
    const names = visibleMatches.map(task => {
      const progress = Number(task.frequency ?? 1) > 1 ? ` (${Number(task.completedFrequency ?? 0)}/${task.frequency})` : "";
      const details = formatTaskScheduleDetails(task);
      return `• ${task.title}${progress}${details ? ` · ${details}` : ""}`;
    });
    if (matches.length > names.length) names.push(`Plus ${matches.length - names.length} more in ${isHabitList ? "Habits" : "Tasks"}.`);
    const intro = isHabitList
      ? `You have ${matches.length} recurring habit${matches.length === 1 ? "" : "s"}.`
      : dayLabel ? `You have ${matches.length} open ${matches.length === 1 ? "task" : "tasks"} for ${dayLabel}.` :
      matches.length === 1 ? "There’s one open task." : `You have ${matches.length} open tasks.`;
    return { text: [intro, ...names, note].filter(Boolean).join("\n"), taskIds: visibleMatches.map(task => task.id), references: referencesFor(userId, visibleMatches),
      ...(matches.length === 1 && { taskId: matches[0].id }) };
  }
  if (command.kind === "search") {
    const result = searchOfflineTasks(tasks, command.query, command.list, {
      status: command.status, tier: command.tier, category: command.category, sortBy: command.sortBy, referenceDate: now,
      limit: command.titlesOnly ? 50 : undefined,
    });
    if (!result.total) return { text: command.query ?
      `I couldn't find an open task matching “${command.query}” in ${command.list === "all" ? "your tasks" : `your ${command.list}`}.` :
      `No tasks match those filters in ${command.list === "all" ? "your tasks" : `your ${command.list}`}.` };
    const rows = result.matches.map(task => {
      if (command.titlesOnly) return `• ${task.title}`;
      const details = [task.type === "BACKLOG" ? "Backlog" : task.type === "WEEKLY" ? "Habit" : null,
        typeof task.tier === "string" ? `Tier ${task.tier}` : null,
        typeof task.venue === "string" && task.venue.trim() ? task.venue.trim() : null].filter(Boolean);
      return `• ${task.title}${details.length ? ` · ${details.join(" · ")}` : ""}`;
    });
    if (result.total > rows.length) rows.push(`Plus ${result.total - rows.length} more. Narrow your search to see fewer matches.`);
    const statusLabel = command.status === "completed" ? "completed" : command.status === "all" ? "total" : "open";
    return { text: [`Found ${result.total} ${statusLabel} ${result.total === 1 ? "task" : "tasks"}${command.sortBy ? `, sorted by ${command.sortBy}` : ""}.`, ...rows].join("\n"),
      taskIds: result.matches.flatMap(task => typeof task.id === "string" ? [task.id] : []).slice(0, 20),
      references: referencesFor(userId, result.matches) };
  }
  if (command.kind === "create") {
    const fields = command.list === "backlog" ? { type: "BACKLOG" } :
      command.list === "daily habit" || command.list === "weekly habit" ?
        { type: "WEEKLY", repeatDays: command.repeatDays ?? "0,1,2,3,4,5,6" } :
      { type: "DAILY", scheduledDate: (command.list === "tomorrow" ? tomorrow : dayStart(now)).toISOString() };
    const weekdays = ["Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"];
    const destination = command.list === "backlog" ? "to Backlog" :
      command.list === "daily habit" ? "as a daily habit" : command.list === "weekly habit" ?
        `as a habit on ${String(command.repeatDays ?? "").split(",").map(Number).map(day => weekdays[day]).filter(Boolean).join(", ")}` :
        `for ${command.list}`;
    const result = await createTask({ title: command.title, ...fields });
    return { text: describeLocalMutation(result, `Saved “${command.title}” ${destination}.`, reviewSync), taskId: result?.task.id };
  }
  if (command.kind === "compound") {
    if (command.actions.every(action => action.kind === "create")) {
      const payloads = command.actions.map(action => {
      const fields = action.list === "backlog" ? { type: "BACKLOG" } :
        action.list === "daily habit" || action.list === "weekly habit" ?
          { type: "WEEKLY", repeatDays: action.repeatDays ?? "0,1,2,3,4,5,6" } :
          { type: "DAILY", scheduledDate: (action.list === "tomorrow" ? tomorrow : dayStart(now)).toISOString() };
      return { title: action.title, ...fields };
      });
      const result = await createTasks(payloads);
      if (!result) return { text: "I couldn’t queue the complete set of tasks on this account, so no task was added." };
      const lines = command.actions.map(action => action.kind === "create" ?
        `• “${action.title}” (${action.list === "backlog" ? "Backlog" : action.list === "daily habit" || action.list === "weekly habit" ? "habit" : action.list})` : "");
      return { text: `Queued ${command.actions.length} items on this device. They’ll sync individually when the connection is available; check sync status for server confirmation.\n${lines.join("\n")}` };
    }
    if (command.actions.every(action => action.kind === "rename" || action.kind === "prioritize")) {
      const resolution = resolveLocalTaskMetadataUpdates(command.actions, tasks);
      if ("error" in resolution) {
        if (resolution.error === "missing_or_ambiguous") return { text: `I couldn’t uniquely match “${resolution.target}”. No changes were queued.`, needsOnlineResolution: true };
        if (resolution.error === "conflicting") return { text: `I heard conflicting changes for “${resolution.target}”. Nothing was changed.` };
        return { text: "I couldn’t safely interpret every change, so nothing was queued." };
      }
      const result = await updateTasks(resolution.updates);
      if (!result) return { text: "I couldn’t queue all of those changes against the latest task versions, so nothing was changed." };
      const lines = resolution.updates.map(update => {
        const task = tasks.find(row => row.id === update.taskId)!;
        return `• “${task.title}”${update.title ? ` → “${update.title}”` : ""}${update.tier ? ` · tier ${update.tier}` : ""}`;
      });
      return { text: `${describeLocalMutation(result, `Queued updates for ${resolution.updates.length} tasks.`, reviewSync)}\n${lines.join("\n")}` };
    }
    if (command.actions.some(action => action.kind === "create") &&
      command.actions.some(action => action.kind === "rename" || action.kind === "prioritize")) {
      const resolution = resolveLocalTaskMetadataUpdates(command.actions.filter((action): action is Extract<LocalCommand, { kind: "rename" | "prioritize" }> =>
        action.kind === "rename" || action.kind === "prioritize"), tasks);
      if ("error" in resolution) {
        if (resolution.error === "missing_or_ambiguous") return { text: `I couldn’t uniquely match “${resolution.target}”. No changes were queued.`, needsOnlineResolution: true };
        if (resolution.error === "conflicting") return { text: `I heard conflicting changes for “${resolution.target}”. Nothing was changed.` };
        return { text: "I couldn’t safely interpret every change, so nothing was queued." };
      }
      const payloads = command.actions.filter((action): action is Extract<LocalCommand, { kind: "create" }> => action.kind === "create")
        .map(action => action.list === "backlog" ? { title: action.title, type: "BACKLOG" } :
          action.list === "daily habit" || action.list === "weekly habit" ?
            { title: action.title, type: "WEEKLY", repeatDays: action.repeatDays ?? "0,1,2,3,4,5,6" } :
            { title: action.title, type: "DAILY", scheduledDate: (action.list === "tomorrow" ? tomorrow : dayStart(now)).toISOString() });
      const result = await createAndUpdateTasks(payloads, resolution.updates);
      if (!result) return { text: "I couldn’t queue that entire request against the latest task versions, so no changes were queued." };
      return { text: describeLocalMutation(result,
        `Queued ${payloads.length} new item${payloads.length === 1 ? "" : "s"} and ${resolution.updates.length} task update${resolution.updates.length === 1 ? "" : "s"}.`, reviewSync) };
    }
    return { text: "I couldn’t safely interpret every part of that request, so I made no changes." };
  }
  if (!("target" in command)) return { text: COMMAND_HELP };
  const target = normalized(command.target);
  const reference = taskReference(target);
  const useSelection = reference === "current" || reference === "previous" || typeof reference === "number";
  let referencedTaskId: string | undefined;
  if (reference !== null && !choice) {
    if (references && (references.userId !== userId || Date.now() >= references.expiresAt)) {
      return { text: "That task reference expired. Ask me to list the tasks again before changing anything." };
    }
    if (reference === "previous" && references?.results.length !== 1) {
      return { text: "Which previous task do you mean? Ask me to list the tasks again, then choose one." };
    }
    const referenced = typeof reference === "number" ? references?.results[reference] :
      (reference === "current" || reference === "previous") && references?.results.length === 1 ? references.results[0] : undefined;
    if (referenced) {
      const current = tasks.find(task => task.id === referenced.taskId);
      if (!current) return { text: "That task isn’t in the current offline cache. I’ll check the latest server task before changing anything.",
        needsOnlineResolution: true };
      if (current.version !== referenced.version || current.title !== referenced.title) {
        return { text: "That task changed since it was last checked. I’ll verify the latest version before changing anything.",
          needsOnlineResolution: true };
      }
      referencedTaskId = current.id;
    } else if (typeof reference === "number" || reference === "previous" || !selectedId) {
      return { text: "Which task do you mean? Ask me to list the tasks again, then choose one." };
    }
  }
  const progressCommand = command.kind === "complete" || command.kind === "undo";
  const eligible = progressCommand ? activeTasks : tasks;
  const matches = choice ? tasks.filter(task => task.id === choice.taskId && task.version === choice.version) :
    useSelection ? tasks.filter(task => task.id === (referencedTaskId ?? selectedId)) : eligible.filter(task => normalized(task.title) === target);
  if (choice && matches.length === 0) return { text: "That task changed while we were talking. Ask me again and I’ll check the latest version." };
  if (!useSelection && !choice && matches.length !== 1) {
    const candidates = matches.length ? matches : findOfflineTaskTitleCandidates(eligible, target);
    if (candidates.length > 5) return { text: "I found several possible matches. Tell me a few more words from the task’s title." };
    if (candidates.length) return {
      text: candidates.length === 1 ? `Did you mean “${candidates[0].title}”?` : "Which task did you mean? Pick one below or say its number.",
      command,
      choices: candidates.map((task, index) => ({
        taskId: task.id, title: task.title, version: task.version,
        label: `${index + 1}. ${task.title} · ${dateKey(task.scheduledDate) ?? String(task.type ?? "Task")} · Tier ${String(task.tier ?? "C")}`,
      })),
    };
  }
  if (!matches.length) {
    return { text: useSelection ? "Open the intended task and tap Ask assistant first." :
      "I couldn't find that task in the current offline list.",
      needsOnlineResolution: !useSelection };
  }
  let task = matches[0];
  if (progressCommand && task.type === "WEEKLY") {
    task = tasks.find(row => row.templateId === task.id && dateKey(row.scheduledDate) === today) ?? task;
  }
  if (command.kind === "details") return { text: formatOfflineTaskDetails(task), taskId: task.id, references: referencesFor(userId, [task]) };
  if (command.kind === "delete") {
    return { text: `Delete “${task.title}”? Completed progress and its rewards may be removed.`, deleteProposal: {
      taskId: task.id, title: task.title, version: task.version, expiresAt: Date.now() + 5 * 60_000,
    } };
  }
  if (command.kind === "move") {
    if (task.type === "WEEKLY" || task.templateId) return { text: "Change repeat days in the habit editor." };
    if (task.isCompleted === true) return { text: "This task is already complete." };
    if (task.plannedStartTime || task.plannedEndTime) return { text: "This task has a timed slot. Use the scheduler to move it." };
    const result = await updateTask({ taskId: task.id, expectedVersion: task.version, type: "DAILY",
      scheduledDate: command.day === "tomorrow" ? tomorrow : dayStart(now) });
    return { text: describeLocalMutation(result, `Moved “${task.title}” to ${command.day}.`, reviewSync), taskId: task.id };
  }
  if (command.kind === "repeat") {
    if (task.type !== "WEEKLY") return { text: `“${task.title}” is not a recurring habit, so I left it unchanged.` };
    const result = await updateTask({ taskId: task.id, expectedVersion: task.version, repeatDays: command.repeatDays });
    const names = ["Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"];
    const days = command.repeatDays.split(",").map(Number).map(day => names[day]).filter(Boolean).join(", ");
    return { text: describeLocalMutation(result, `Updated “${task.title}” to repeat on ${days}.`, reviewSync), taskId: task.id };
  }
  if (command.kind === "skipOccurrence" || command.kind === "restoreOccurrence") {
    if (task.type !== "WEEKLY") return { text: `“${task.title}” is not a recurring habit, so I left it unchanged.` };
    const occurrenceDate = command.occurrenceDate ? new Date(command.occurrenceDate) : dayStart(now);
    const occurrenceDay = dayStart(occurrenceDate);
    const occurrenceOffset = daysBetween(dayStart(now), occurrenceDay);
    if (!Number.isFinite(occurrenceDate.getTime()) || occurrenceOffset < 0 || occurrenceOffset > 90) {
      return { text: `Choose a scheduled occurrence within the next 90 days.` };
    }
    if (!String(task.repeatDays ?? "").split(",").includes(String(occurrenceDay.getDay()))) {
      return { text: `“${task.title}” is not scheduled for that date.` };
    }
    const occurrenceKey = dayKey(occurrenceDay);
    const occurrence = tasks.find(row => row.templateId === task.id && dateKey(row.scheduledDate) === occurrenceKey);
    const skipping = command.kind === "skipOccurrence";
    const occurrenceLabel = occurrenceDay.toLocaleDateString();
    if (skipping && occurrence?.isCompleted === true) return { text: `“${task.title}” is already completed on ${occurrenceLabel}.` };
    if (skipping && Number(occurrence?.completedFrequency ?? 0) > 0) return { text: `“${task.title}” has progress on ${occurrenceLabel}, so I left it unchanged.` };
    if (!skipping && occurrence?.isSkipped !== true) return { text: `“${task.title}” has no skipped occurrence to restore on ${occurrenceLabel}.` };
    const instanceId = skipping ? `local_${crypto.randomUUID()}` : String(occurrence!.id);
    const result = await setHabitOccurrenceSkipped({ taskId: task.id, instanceId, skipped: skipping, occurrenceDate: occurrenceDay });
    return { text: describeLocalMutation(result, skipping ?
      `Skipped “${task.title}” for ${occurrenceDay.toLocaleDateString()}. The weekly habit itself is unchanged.` :
      `Restored “${task.title}” for ${occurrenceDay.toLocaleDateString()}.`, reviewSync), taskId: skipping ? instanceId : occurrence!.id };
  }
  if (command.kind === "rename" || command.kind === "prioritize") {
    if (command.kind === "rename" && (!command.title || command.title.length > 200)) {
      return { text: "Choose a title of 1 to 200 characters." };
    }
    const fields = command.kind === "rename" ? { title: command.title } : { tier: command.tier };
    const result = await updateTask({ taskId: task.id, expectedVersion: task.version, ...fields });
    const text = command.kind === "rename" ? `Renamed “${task.title}” to “${command.title}”.` :
      `Set “${task.title}” to tier ${command.tier}.`;
    return { text: describeLocalMutation(result, text, reviewSync), taskId: task.id };
  }
  if (command.kind === "undo") {
    if (Number(task.completedFrequency ?? 0) < 1) return { text: "This task has no logged progress to undo." };
    const result = await uncompleteTask(task.id, 1, task.version);
    return { text: describeLocalMutation(result, `Undid one completion for “${task.title}”.`, reviewSync), taskId: task.id };
  }
  if (task.isCompleted === true) return { text: "This task is already complete." };
  if (task.type === "WEEKLY" && !String(task.repeatDays ?? "").split(",").includes(String(now.getDay()))) {
    return { text: "This habit isn’t scheduled for today." };
  }
  const durationMet = Number(task.allocatedDuration ?? 0) > 0 &&
    window.confirm(`Did you spend at least ${task.allocatedDuration} minutes on “${task.title}”?`);
  const result = await completeTask({ taskId: task.id, durationMet, expectedVersion: task.version });
  return { text: describeLocalMutation(result, `Logged one completion for “${task.title}”.`, reviewSync), taskId: task.id };
}

/** Answer a referential title query only from IDs returned in the prior task result. */
export async function runLocalTaskTitleFollowUp(userId: string, taskIds: string[]): Promise<Reply> {
  const snapshot = await getOfflineSnapshot(userId);
  if (getActiveOfflineUserId() !== userId || snapshot.userProfile?.id !== userId) {
    return { text: "Open your synced GitGud account to check those tasks." };
  }
  const requestedIds = new Set(taskIds.filter(id => typeof id === "string").slice(0, 20));
  const tasks = snapshot.tasks.filter(isTask).filter(task => requestedIds.has(task.id));
  if (!tasks.length) return { text: "Those tasks aren’t in the current task list. Sync your tasks and ask again." };
  return { text: `Their titles are:\n${tasks.map(task => `• ${task.title}`).join("\n")}`, taskIds: tasks.map(task => task.id),
    references: referencesFor(userId, tasks) };
}

export async function approveLocalDelete(userId: string, proposal: DeleteProposal): Promise<string> {
  const snapshot = await getOfflineSnapshot(userId);
  if (getActiveOfflineUserId() !== userId || snapshot.userProfile?.id !== userId || Date.now() >= proposal.expiresAt) {
    return "This approval expired. Ask again.";
  }
  const task = snapshot.tasks.find(row => row.id === proposal.taskId);
  if (!task || task.version !== proposal.version || task.title !== proposal.title) return "That task changed. Ask again.";
  const result = await deleteTask(proposal.taskId, proposal.version);
  return describeLocalMutation(result, `Deleted “${proposal.title}”.`, reviewSync);
}
