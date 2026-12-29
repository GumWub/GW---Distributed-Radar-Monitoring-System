import assert from "node:assert/strict";
import { beforeEach, test } from "node:test";
import {
  getRadars,
  getSettings,
  login,
  logout,
  updateSettings,
} from "./api.js";

const values = new Map();
globalThis.window = {
  setTimeout,
  sessionStorage: {
    getItem: (key) => values.get(key) ?? null,
    setItem: (key, value) => values.set(key, value),
    removeItem: (key) => values.delete(key),
  },
};

beforeEach(() => {
  values.clear();
});

test("viewer can list and monitor every radar but cannot change settings", async () => {
  const session = await login("viewer", "radar-viewer");
  const radars = await getRadars(session.token);

  assert.equal(radars.length, 3);
  assert.equal((await getSettings(session.token, radars[0].id)).coveragePercent, 82);
  await assert.rejects(
    updateSettings(session.token, radars[0].id, {
      coveragePercent: 70,
      accuracySamples: 4,
      scansPerSweep: 16,
    }),
    (error) => error.status === 403,
  );
});

test("admin can update valid settings and rejects non-power-of-two scan rates", async () => {
  const session = await login("admin", "radar-admin");
  const updated = await updateSettings(session.token, "radar-01", {
    coveragePercent: 0,
    accuracySamples: 1,
    scansPerSweep: 2048,
  });

  assert.deepEqual(updated, {
    coveragePercent: 0,
    accuracySamples: 1,
    scansPerSweep: 2048,
  });
  await assert.rejects(
    updateSettings(session.token, "radar-01", {
      coveragePercent: 50,
      accuracySamples: 8,
      scansPerSweep: 3,
    }),
    (error) => error.status === 400,
  );
  logout();
});

test("invalid credentials are rejected with an authentication error", async () => {
  await assert.rejects(
    login("viewer", "wrong"),
    (error) => error.status === 401 && error.message.includes("Invalid ID or password"),
  );
});
