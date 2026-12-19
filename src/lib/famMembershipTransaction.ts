import { NextResponse } from "next/server";
import { prisma } from "@/lib/db";
import type { Prisma } from "../../prisma/generated/client";

/** All membership mutations acquire the same Fam row before checking permissions.
 * ReadCommitted ensures reads after waiting for the lock see committed changes.
 * Do not perform network calls or external effects inside this transaction.
 */
export async function withFamMembershipTransaction(
  famId: string,
  action: (tx: Prisma.TransactionClient) => Promise<NextResponse>,
): Promise<NextResponse> {
  return prisma.$transaction(async tx => {
    const rows = await tx.$queryRaw<Array<{ id: string }>>`SELECT "id" FROM "Fam" WHERE "id" = ${famId} FOR UPDATE`;
    if (!rows.length) return NextResponse.json({ error: "Fam not found" }, { status: 404 });
    return action(tx);
  }, { isolationLevel: "ReadCommitted" });
}
