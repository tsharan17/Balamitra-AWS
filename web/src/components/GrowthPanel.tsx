import type { Band, Growth } from "../data/children";

const ROWS: { key: "waz" | "haz" | "whz"; band: keyof Growth["bands"]; label: string }[] = [
  { key: "waz", band: "weight_for_age", label: "Weight-for-age" },
  { key: "haz", band: "height_for_age", label: "Height-for-age" },
  { key: "whz", band: "weight_for_height", label: "Weight-for-height" },
];

export const BAND_INFO: Record<Band | "missing", { icon: string; label: string; cls: string }> = {
  severe_low: { icon: "▼▼", label: "Below −3 SD · refer", cls: "critical" },
  moderate_low: { icon: "▼", label: "−3 to −2 SD · review", cls: "serious" },
  normal: { icon: "●", label: "Normal (−2 to +2)", cls: "good" },
  high: { icon: "▲", label: "Above +2 SD · review", cls: "warning" },
  unknown: { icon: "–", label: "Not measured", cls: "none" },
  missing: { icon: "–", label: "Not measured", cls: "none" },
};

const MIN = -4, MAX = 4;
const pos = (z: number) => `${((Math.max(MIN, Math.min(MAX, z)) - MIN) / (MAX - MIN)) * 100}%`;

export default function GrowthPanel({ growth, source }: { growth: Growth; source: string }) {
  return (
    <div className="growth">
      <ul className="zlist">
        {ROWS.map((r) => {
          const z = growth[r.key];
          const band = (growth.bands?.[r.band] ?? "unknown") as Band;
          const info = BAND_INFO[band] ?? BAND_INFO.unknown;
          return (
            <li key={r.key}>
              <div className="zhead">
                <span>{r.label}</span>
                <span className={`status ${info.cls}`}><span aria-hidden>{info.icon}</span> {info.label}</span>
              </div>
              <div className="gauge" role="img"
                aria-label={z == null ? `${r.label}: not measured` : `${r.label} z-score ${z.toFixed(2)}, ${info.label}`}>
                <span className="gauge-ok" style={{ left: pos(-2), width: `${(4 / (MAX - MIN)) * 100}%` }} />
                <span className="gauge-zero" style={{ left: pos(0) }} />
                {z != null && <span className={`gauge-dot ${info.cls}`} style={{ left: pos(z) }} />}
              </div>
              <div className="gauge-axis" aria-hidden><span>−4</span><span>−2</span><span>0</span><span>+2</span><span>+4</span></div>
              <div className="zval">{z == null ? "z = –" : `z = ${z > 0 ? "+" : ""}${z.toFixed(2)}`}</div>
            </li>
          );
        })}
      </ul>
      <p className="hint">{source} Computed with the LMS method from the {growth.standard} (age {growth.age_days} days). A screening aid for the worker, not a diagnosis.</p>
    </div>
  );
}
