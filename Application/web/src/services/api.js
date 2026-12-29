const SESSION_KEY = "radar-monitor-session";
const SIMULATED_LATENCY_MS = 220;

const demoUsers = [
  {
    id: "usr-admin",
    username: "admin",
    password: "radar-admin",
    role: "admin",
    displayName: "Radar Administrator",
  },
  {
    id: "usr-viewer",
    username: "viewer",
    password: "radar-viewer",
    role: "viewer",
    displayName: "Monitoring User",
  },
];

const demoRadars = [
  { id: "radar-01", name: "North Entrance", location: "Building A · North" },
  { id: "radar-02", name: "Loading Bay", location: "Building A · East" },
  { id: "radar-03", name: "Research Wing", location: "Building B · Level 1" },
];

const radarSettings = {
  "radar-01": { coveragePercent: 82, accuracySamples: 8, scansPerSweep: 128 },
  "radar-02": { coveragePercent: 64, accuracySamples: 12, scansPerSweep: 256 },
  "radar-03": { coveragePercent: 73, accuracySamples: 6, scansPerSweep: 64 },
};

const sampleReadings = {
  "radar-01": { distanceCm: 243, angleDegrees: 164, detected: "Wall", quality: 98 },
  "radar-02": { distanceCm: 186, angleDegrees: 42, detected: "Object", quality: 91 },
  "radar-03": { distanceCm: 318, angleDegrees: 96, detected: "Clear", quality: 96 },
};

const delay = () => new Promise((resolve) => window.setTimeout(resolve, SIMULATED_LATENCY_MS));

export class ApiError extends Error {
  constructor(status, message) {
    super(message);
    this.name = "ApiError";
    this.status = status;
  }
}

function readSession() {
  try {
    const raw = window.sessionStorage.getItem(SESSION_KEY);
    if (!raw) return null;
    const stored = JSON.parse(raw);
    return demoUsers.find((user) => user.id === stored.userId)
      ? { token: stored.token, user: publicUser(demoUsers.find((user) => user.id === stored.userId)) }
      : null;
  } catch {
    return null;
  }
}

function publicUser(user) {
  return {
    id: user.id,
    username: user.username,
    displayName: user.displayName,
    role: user.role,
  };
}

function requireSession(token) {
  const session = readSession();
  if (!session || session.token !== token) {
    throw new ApiError(401, "Your session has expired. Please sign in again.");
  }
  return session;
}

export function getStoredSession() {
  return readSession();
}

export async function login(username, password) {
  await delay();
  const account = demoUsers.find(
    (user) => user.username === username.trim() && user.password === password,
  );
  if (!account) {
    throw new ApiError(401, "Invalid ID or password. Check your details and try again.");
  }

  const session = {
    token: `mock.${account.id}.${crypto.randomUUID()}`,
    user: publicUser(account),
  };
  window.sessionStorage.setItem(
    SESSION_KEY,
    JSON.stringify({ token: session.token, userId: account.id }),
  );
  return session;
}

export function logout() {
  window.sessionStorage.removeItem(SESSION_KEY);
}

export async function getRadars(token) {
  requireSession(token);
  await delay();
  return demoRadars.map((radar) => ({ ...radar }));
}

export async function getReading(token, radarId) {
  requireSession(token);
  await delay();
  const reading = sampleReadings[radarId];
  if (!reading) throw new ApiError(404, "No scan data is available for this radar.");

  const drift = Math.round(Math.sin(Date.now() / 1200) * 4);
  return {
    ...reading,
    distanceCm: Math.max(0, reading.distanceCm + drift),
    scannedAt: new Date().toISOString(),
  };
}

export async function getSettings(token, radarId) {
  requireSession(token);
  await delay();
  const settings = radarSettings[radarId];
  if (!settings) throw new ApiError(404, "Settings are not available for this radar.");
  return { ...settings };
}

export async function updateSettings(token, radarId, settings) {
  const session = requireSession(token);
  if (session.user.role !== "admin") {
    throw new ApiError(403, "Administrator access is required to change radar settings.");
  }
  await delay();

  const scansPerSweep = Number(settings.scansPerSweep);
  const allowedScansPerSweep = Array.from({ length: 12 }, (_, exponent) => 2 ** exponent);
  if (
    !radarSettings[radarId] ||
    !Number.isInteger(settings.coveragePercent) ||
    settings.coveragePercent < 0 ||
    settings.coveragePercent > 100 ||
    !Number.isInteger(settings.accuracySamples) ||
    settings.accuracySamples < 1 ||
    settings.accuracySamples > 256 ||
    !allowedScansPerSweep.includes(scansPerSweep)
  ) {
    throw new ApiError(400, "The settings are invalid. Review the values and try again.");
  }

  radarSettings[radarId] = {
    coveragePercent: settings.coveragePercent,
    accuracySamples: settings.accuracySamples,
    scansPerSweep,
  };
  return { ...radarSettings[radarId] };
}
