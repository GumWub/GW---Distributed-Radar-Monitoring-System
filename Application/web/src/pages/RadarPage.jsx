import { useCallback, useEffect, useMemo, useState } from "react";
import AdminSettingsDialog from "../components/AdminSettingsDialog.jsx";
import ScanResults from "../components/ScanResults.jsx";
import Sidebar from "../components/Sidebar.jsx";
import { getRadars, getReading } from "../services/api.js";

function MenuIcon() {
  return (
    <svg viewBox="0 0 24 24" aria-hidden="true">
      <path d="M4 6h16M4 12h16M4 18h16" />
    </svg>
  );
}

function EmptyState({ children }) {
  return <div className="empty-state">{children}</div>;
}

export default function RadarPage({ session, onLogout }) {
  const { token, user } = session;
  const [radars, setRadars] = useState([]);
  const [selectedRadarId, setSelectedRadarId] = useState(null);
  const [reading, setReading] = useState(null);
  const [radarLoading, setRadarLoading] = useState(true);
  const [readingLoading, setReadingLoading] = useState(false);
  const [radarError, setRadarError] = useState("");
  const [readingError, setReadingError] = useState("");
  const [settingsOpen, setSettingsOpen] = useState(false);
  const [settingsNotice, setSettingsNotice] = useState("");
  const [collapsed, setCollapsed] = useState(false);
  const [mobileSidebarOpen, setMobileSidebarOpen] = useState(false);
  const isAdmin = user.role === "admin";

  useEffect(() => {
    let active = true;
    getRadars(token)
      .then((items) => {
        if (!active) return;
        setRadars(items);
        setSelectedRadarId((current) => current && items.some((item) => item.id === current)
          ? current
          : items[0]?.id ?? null);
      })
      .catch((error) => {
        if (active) setRadarError(error.message || "Could not load radars.");
      })
      .finally(() => {
        if (active) setRadarLoading(false);
      });
    return () => { active = false; };
  }, [token]);

  const selectedRadar = useMemo(
    () => radars.find((radar) => radar.id === selectedRadarId) ?? null,
    [radars, selectedRadarId],
  );

  const refreshReading = useCallback(async (radarId, active) => {
    try {
      const value = await getReading(token, radarId);
      if (active()) {
        setReading(value);
        setReadingError("");
      }
    } catch (error) {
      if (active()) setReadingError(error.message || "Could not load scan results.");
    } finally {
      if (active()) setReadingLoading(false);
    }
  }, [token]);

  useEffect(() => {
    if (!selectedRadar) {
      setReading(null);
      return undefined;
    }

    let active = true;
    const isActive = () => active;
    setReading(null);
    setReadingError("");
    setReadingLoading(true);
    refreshReading(selectedRadar.id, isActive);
    const timer = window.setInterval(() => refreshReading(selectedRadar.id, isActive), 2500);
    return () => {
      active = false;
      window.clearInterval(timer);
    };
  }, [refreshReading, selectedRadar]);

  function handleSettingsSaved() {
    setSettingsNotice("Settings saved for this radar.");
    window.setTimeout(() => setSettingsNotice(""), 3200);
  }

  return (
    <div className={`app-shell${collapsed ? " app-shell--collapsed" : ""}`}>
      <Sidebar
        radars={radars}
        selectedRadarId={selectedRadarId}
        onSelectRadar={(id) => {
          setSelectedRadarId(id);
          setSettingsNotice("");
        }}
        user={user}
        onLogout={onLogout}
        collapsed={collapsed}
        onToggleCollapsed={() => setCollapsed((value) => !value)}
        mobileOpen={mobileSidebarOpen}
        onCloseMobile={() => setMobileSidebarOpen(false)}
        loading={radarLoading}
        error={radarError}
      />

      <main className="main-content">
        <header className="topbar">
          <button
            className="icon-button mobile-menu-button"
            onClick={() => setMobileSidebarOpen(true)}
            aria-label="Open radar menu"
          >
            <MenuIcon />
          </button>
          <div className="breadcrumb">
            <span>Workspace</span><i>/</i><strong>Radar monitoring</strong>
          </div>
          <div className="topbar-user">
            <span className="topbar-status"><i /> SYSTEM ONLINE</span>
            <span className="topbar-user__name">{user.displayName || user.username}</span>
            <div className="user-avatar user-avatar--small" aria-hidden="true">
              {(user.displayName || user.username).slice(0, 1).toUpperCase()}
            </div>
          </div>
        </header>

        <div className="page-content">
          <div className="page-heading">
            <div>
              <p className="eyebrow">RADAR NETWORK</p>
              <h1>Monitoring</h1>
              <p className="page-description">
                Review live scan results across your connected radar network.
              </p>
            </div>
            {isAdmin && selectedRadar && (
              <button className="button button--settings" onClick={() => setSettingsOpen(true)}>
                <span aria-hidden="true">⚙</span>
                Admin settings
              </button>
            )}
          </div>

          {settingsNotice && <p className="success-banner" role="status">{settingsNotice}</p>}

          {radarLoading ? (
            <EmptyState>Loading radar network…</EmptyState>
          ) : radarError ? (
            <EmptyState><span className="inline-error">{radarError}</span></EmptyState>
          ) : !selectedRadar ? (
            <EmptyState>No radars are registered yet.</EmptyState>
          ) : (
            <>
              <div className="selected-radar-strip">
                <div>
                  <span className="selected-radar-label">SELECTED RADAR</span>
                  <strong>{selectedRadar.name}</strong>
                  <span>{selectedRadar.location}</span>
                </div>
                <span className="online-indicator"><i /> Online</span>
              </div>
              <ScanResults
                radar={selectedRadar}
                reading={reading}
                loading={readingLoading}
                error={readingError}
              />
            </>
          )}

          <footer className="page-footer">
            <span>Radar Monitor <i>·</i> Mock data mode</span>
            <span>Readings refresh automatically</span>
          </footer>
        </div>
      </main>

      {isAdmin && settingsOpen && selectedRadar && (
        <AdminSettingsDialog
          token={token}
          radar={selectedRadar}
          onClose={() => setSettingsOpen(false)}
          onSaved={handleSettingsSaved}
        />
      )}
    </div>
  );
}
