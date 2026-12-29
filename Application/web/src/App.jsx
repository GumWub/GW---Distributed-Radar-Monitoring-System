import { useState } from "react";
import LoginPage from "./pages/LoginPage.jsx";
import RadarPage from "./pages/RadarPage.jsx";
import { getStoredSession, logout } from "./services/api.js";

export default function App() {
  const [session, setSession] = useState(() => getStoredSession());

  function handleLogout() {
    logout();
    setSession(null);
  }

  if (!session) {
    return <LoginPage onLogin={setSession} />;
  }

  return <RadarPage session={session} onLogout={handleLogout} />;
}
