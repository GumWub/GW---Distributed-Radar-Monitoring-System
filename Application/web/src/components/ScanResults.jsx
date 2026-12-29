function RadarPlot({ reading }) {
  const radius = 145;
  const angle = (reading.angleDegrees - 90) * (Math.PI / 180);
  const distanceRatio = Math.min(reading.distanceCm / 400, 1);
  const targetRadius = radius * distanceRatio;
  const targetX = 160 + Math.cos(angle) * targetRadius;
  const targetY = 160 + Math.sin(angle) * targetRadius;

  return (
    <svg
      className="radar-plot"
      viewBox="0 0 320 320"
      role="img"
      aria-label={`Radar scan: ${reading.distanceCm} centimetres at ${reading.angleDegrees} degrees`}
    >
      <defs>
        <radialGradient id="radar-glow">
          <stop offset="0%" stopColor="#36d6e5" stopOpacity=".16" />
          <stop offset="100%" stopColor="#36d6e5" stopOpacity="0" />
        </radialGradient>
        <filter id="target-glow" x="-300%" y="-300%" width="700%" height="700%">
          <feGaussianBlur stdDeviation="5" result="blur" />
          <feMerge><feMergeNode in="blur" /><feMergeNode in="SourceGraphic" /></feMerge>
        </filter>
      </defs>
      <circle cx="160" cy="160" r="145" fill="url(#radar-glow)" />
      {[36, 72, 108, 145].map((ring) => (
        <circle className="radar-grid-line" cx="160" cy="160" key={ring} r={ring} />
      ))}
      <path className="radar-grid-line" d="M15 160h290M160 15v290M57.5 57.5l205 205M262.5 57.5l-205 205" />
      <path className="radar-sweep" d={`M160 160 ${targetX} ${targetY}`} />
      <circle className="radar-target-halo" cx={targetX} cy={targetY} r="10" />
      <circle className="radar-target" cx={targetX} cy={targetY} r="4.5" filter="url(#target-glow)" />
      <circle className="radar-origin" cx="160" cy="160" r="3.5" />
      <text className="radar-axis-label" x="160" y="10" textAnchor="middle">0°</text>
      <text className="radar-axis-label" x="310" y="164" textAnchor="end">90°</text>
      <text className="radar-axis-label" x="160" y="318" textAnchor="middle">180°</text>
      <text className="radar-axis-label" x="10" y="164" textAnchor="start">270°</text>
    </svg>
  );
}

export default function ScanResults({ radar, reading, loading, error }) {
  return (
    <section className="scan-card panel" aria-labelledby="scan-title">
      <div className="panel-heading">
        <div>
          <p className="eyebrow">LIVE MONITOR</p>
          <h2 id="scan-title">{radar.name}</h2>
          <p className="panel-subtitle">{radar.location}</p>
        </div>
        <span className={`live-badge${loading ? " live-badge--loading" : ""}`}>
          <span />
          {loading ? "UPDATING" : "LIVE"}
        </span>
      </div>

      <div className="scan-content">
        <div className="plot-wrap">
          {reading ? (
            <RadarPlot reading={reading} />
          ) : (
            <div className="plot-placeholder" role="status">
              {loading ? "Loading latest scan…" : "Waiting for scan data"}
            </div>
          )}
        </div>

        <div className="scan-details">
          {error && <p className="inline-error" role="alert">{error}</p>}
          <div className="metric-grid">
            <article className="metric-card">
              <span className="metric-label">DISTANCE</span>
              <strong>{reading ? `${reading.distanceCm} cm` : "—"}</strong>
            </article>
            <article className="metric-card">
              <span className="metric-label">ANGLE</span>
              <strong>{reading ? `${reading.angleDegrees}°` : "—"}</strong>
            </article>
            <article className="metric-card">
              <span className="metric-label">DETECTED</span>
              <strong className="metric-detection">{reading?.detected ?? "—"}</strong>
            </article>
            <article className="metric-card">
              <span className="metric-label">SIGNAL QUALITY</span>
              <strong>{reading ? `${reading.quality}%` : "—"}</strong>
            </article>
          </div>
          <div className="reading-footer">
            <span><i className="signal-dot" /> Scan stream active</span>
            <span>
              {reading
                ? `Updated ${new Date(reading.scannedAt).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit", second: "2-digit" })}`
                : "No readings yet"}
            </span>
          </div>
        </div>
      </div>
    </section>
  );
}
