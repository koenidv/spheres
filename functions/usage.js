/** How much of the free version someone uses. The Firestore rules read this, as they can't count by themselves. */
const UNDO_WINDOW = 60 * 60 * 1000;

/**
 * Counts again instead of adding one, so a missed or repeated call can't leave a wrong number behind.
 * [deletedId] and [createdId] keep track of what may be brought back by undoing.
 */
async function recordUsage(db, uid, { deletedId = null, createdId = null } = {}) {
  const user = db.doc(`users/${uid}`);
  const ref = user.collection("server").doc("usage");
  await db.runTransaction(async (tx) => {
    const [usage, people, spheres] = await Promise.all([
      tx.get(ref),
      tx.get(user.collection("people").count()),
      tx.get(user.collection("spheres").count()),
    ]);
    const counts = { people: people.data().count, spheres: spheres.data().count };
    // Nothing left to count, which is also the case once an account was deleted
    if (counts.people === 0 && counts.spheres === 0) {
      if (usage.exists) tx.delete(ref);
      return;
    }
    const now = Date.now();
    const deleted = Object.fromEntries(
      Object.entries(usage.data()?.deleted ?? {}).filter(([id, at]) => id !== createdId && now - at < UNDO_WINDOW)
    );
    if (deletedId) deleted[deletedId] = now;
    tx.set(ref, { ...counts, deleted });
  });
}

/** Handles a write to a person, sphere or event. Edits don't change any count. */
async function onItemWritten(db, event) {
  const existed = event.data?.before?.exists === true;
  const exists = event.data?.after?.exists === true;
  if (existed === exists) return;
  const { uid, id } = event.params;
  await recordUsage(db, uid, exists ? { createdId: id } : { deletedId: id });
}

module.exports = { recordUsage, onItemWritten };
