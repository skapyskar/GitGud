/** Local chat updates are independent of remote transcript-sync consent. */
export interface LocalChatSession<M> { id: string; starred: boolean; messages: M[]; updatedAt: string }
export function updateLocalChatMessages<M, S extends LocalChatSession<M>>(
  sessions: S[], id: string, update: M[] | ((previous: M[]) => M[]), now = Date.now(),
): S[] {
  const session = sessions.find(item => item.id === id);
  if (!session) return sessions;
  const messages = typeof update === "function" ? update(session.messages) : update;
  if (messages === session.messages) return sessions;
  const stamp = new Date(Math.max(now, Date.parse(session.updatedAt) + 1 || now)).toISOString();
  return sessions.map(item => item.id === id ? { ...item, messages, updatedAt: stamp } : item);
}
