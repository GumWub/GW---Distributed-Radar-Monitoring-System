function RadarGlyph({ active = false }) {
  return (
    <svg
      aria-hidden="true"
      className={`radar-glyph${active ? " radar-glyph--active" : ""}`}
      viewBox="0 0 24 24"
    >
      <circle cx="12" cy="12" r="9" />
      <circle cx="12" cy="12" r="5.5" />
      <path d="M12 12 18.5 5.5" />
      <circle className="radar-glyph__dot" cx="12" cy="12" r="1.5" />
    </svg>
  );
}

export default function Sidebar({
  radars,
  selectedRadarId,
  onSelectRadar,
  user,
  onLogout,
  collapsed,
  onToggleCollapsed,
  mobileOpen,
  onCloseMobile,
  loading,
  error,
}) {
  return (
    <>
      {mobileOpen && <button className="sidebar-backdrop" onClick={onCloseMobile} aria-label="Close radar menu" />}
      <aside
        className={[
          "sidebar",
          collapsed ? "sidebar--collapsed" : "",
          mobileOpen ? "sidebar--mobile-open" : "",
        ].filter(Boolean).join(" ")}
        aria-label="Radar navigation"
      >
        <div className="sidebar-brand">
          <div className="sidebar-brand__mark"><RadarGlyph active /></div>
          <div className="sidebar-brand__text">
            <strong>RADAR</strong>
            <span>MONITOR</span>
          </div>
          <button
            className="icon-button sidebar-collapse"
            onClick={onToggleCollapsed}
            aria-label={collapsed ? "Expand sidebar" : "Collapse sidebar"}
            title={collapsed ? "Expand sidebar" : "Collapse sidebar"}
          >
            <span aria-hidden="true">{collapsed ? "›" : "‹"}</span>
          </button>
          <button
            className="icon-button sidebar-close"
            onClick={onCloseMobile}
            aria-label="Close radar menu"
          >
            ×
          </button>
        </div>

        <div className="sidebar-section-heading">
          <span>MONITORING</span>
          <span className="sidebar-radar-count">{radars.length}</span>
        </div>
        <nav className="radar-list" aria-label="Radars">
          {loading && <p className="sidebar-message">Loading radars…</p>}
          {error && !loading && <p className="sidebar-message sidebar-message--error">{error}</p>}
          {!loading && !error && radars.length === 0 && (
            <p className="sidebar-message">No radars are registered yet.</p>
          )}
          {!loading && !error && radars.map((radar) => {
            const active = radar.id === selectedRadarId;
            return (
              <button
                className={`radar-list-item${active ? " radar-list-item--active" : ""}`}
                key={radar.id}
                onClick={() => {
                  onSelectRadar(radar.id);
                  onCloseMobile();
                }}
                aria-current={active ? "page" : undefined}
                title={collapsed ? radar.name : undefined}
              >
                <RadarGlyph active={active} />
                <span className="radar-list-item__text">
                  <strong>{radar.name}</strong>
                  <small>{radar.location}</small>
                </span>
                <span className={`radar-status-dot${active ? " radar-status-dot--active" : ""}`} />
              </button>
            );
          })}
        </nav>

        <div className="sidebar-footer">
          <div className="user-avatar" aria-hidden="true">
            {(user.displayName || user.username).slice(0, 1).toUpperCase()}
          </div>
          <div className="sidebar-user">
            <strong>{user.displayName || user.username}</strong>
            <span>{user.role === "admin" ? "Administrator" : "Read-only access"}</span>
          </div>
          <button className="icon-button logout-button" onClick={onLogout} aria-label="Sign out" title="Sign out">
            <svg viewBox="0 0 24 24" aria-hidden="true">
              <path d="M10 17l5-5-5-5M15 12H3m9-7h6a2 2 0 012 2v10a2 2 0 01-2 2h-6" />
            </svg>
          </button>
        </div>
      </aside>
    </>
  );
}
