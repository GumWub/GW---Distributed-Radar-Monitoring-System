import { useEffect, useState } from "react";
import { getSettings, updateSettings } from "../services/api.js";

const scanRateOptions = Array.from({ length: 12 }, (_, exponent) => ({
  value: 2 ** exponent,
  label: `2^${exponent}  ·  ${2 ** exponent} ${2 ** exponent === 1 ? "scan" : "scans"} per sweep`,
}));

export default function AdminSettingsDialog({ token, radar, onClose, onSaved }) {
  const [settings, setSettings] = useState(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    let active = true;
    getSettings(token, radar.id)
      .then((value) => {
        if (active) setSettings(value);
      })
      .catch((loadError) => {
        if (active) setError(loadError.message || "Could not load radar settings.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => { active = false; };
  }, [radar.id, token]);

  function updateField(field, value) {
    setSettings((current) => ({ ...current, [field]: value }));
  }

  async function handleSave(event) {
    event.preventDefault();
    if (!settings) return;
    setSaving(true);
    setError("");
    try {
      const saved = await updateSettings(token, radar.id, settings);
      onSaved(saved);
      onClose();
    } catch (saveError) {
      setError(
        saveError.status === 403
          ? "The server denied this change. Admin access is required."
          : saveError.message || "Could not save settings. Please try again.",
      );
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="dialog-backdrop" onMouseDown={(event) => {
      if (event.target === event.currentTarget && !saving) onClose();
    }}>
      <section
        className="settings-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="settings-title"
      >
        <div className="dialog-heading">
          <div>
            <p className="eyebrow">ADMINISTRATOR</p>
            <h2 id="settings-title">Radar settings</h2>
            <p className="panel-subtitle">{radar.name}</p>
          </div>
          <button className="icon-button" onClick={onClose} disabled={saving} aria-label="Close settings">×</button>
        </div>

        {loading ? (
          <div className="dialog-loading" role="status">Loading settings…</div>
        ) : error && !settings ? (
          <div className="dialog-error" role="alert">{error}</div>
        ) : (
          <form className="settings-form" onSubmit={handleSave}>
            <label className="setting-label" htmlFor="coverage">
              <span>Coverage</span><strong>{settings.coveragePercent}%</strong>
            </label>
            <input
              id="coverage"
              type="range"
              min="0"
              max="100"
              step="1"
              value={settings.coveragePercent}
              onChange={(event) => updateField("coveragePercent", Number(event.target.value))}
            />
            <p className="setting-help">Maximum monitored area around this radar.</p>

            <label className="setting-label setting-label--stacked" htmlFor="accuracy">
              <span>Accuracy samples</span>
              <small>Scans averaged before voting is applied</small>
            </label>
            <input
              className="number-input"
              id="accuracy"
              type="number"
              min="1"
              max="256"
              step="1"
              required
              value={settings.accuracySamples}
              onChange={(event) => updateField("accuracySamples", Number(event.target.value))}
            />

            <label className="setting-label setting-label--stacked" htmlFor="scan-rate">
              <span>Scan rate</span>
              <small>Scans collected during each full sweep</small>
            </label>
            <select
              className="number-input"
              id="scan-rate"
              value={settings.scansPerSweep}
              onChange={(event) => updateField("scansPerSweep", Number(event.target.value))}
            >
              {scanRateOptions.map((option) => (
                <option key={option.value} value={option.value}>{option.label}</option>
              ))}
            </select>

            {error && <p className="form-error" role="alert">{error}</p>}
            <div className="dialog-actions">
              <button className="button button--secondary" type="button" onClick={onClose} disabled={saving}>
                Cancel
              </button>
              <button className="button button--primary" type="submit" disabled={saving}>
                {saving ? "Saving…" : "Save settings"}
              </button>
            </div>
          </form>
        )}
      </section>
    </div>
  );
}
