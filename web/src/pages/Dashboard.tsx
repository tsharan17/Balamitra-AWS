import type * as React from "react";
import { useEffect, useState } from "react";
import { ApiError, dashboard, type Cell, type Counts, type DashboardResponse } from "../lib/api";
import { signIn, type Session } from "../lib/auth";
import { BAND_INFO } from "../components/GrowthPanel";

type Indicator = "waz" | "haz" | "whz";
const IND_LABEL: Record<Indicator, string> = { waz: "Weight-for-age", haz: "Height-for-age", whz: "Weight-for-height" };
const BANDS = ["severe_low", "moderate_low", "normal", "high", "missing"] as const;
const DOMAINS = ["MOTOR", "LANGUAGE_COGNITIVE", "SOCIO_EMOTIONAL", "SELF_CARE"] as const;
const DOMAIN_LABEL: Record<string, string> = { MOTOR: "Motor", LANGUAGE_COGNITIVE: "Language & thinking", SOCIO_EMOTIONAL: "Social & emotional", SELF_CARE: "Self-care" };

const num = (c: Cell | undefined) => (typeof c === "number" ? c : null);
const fmt = (c: Cell | undefined) => (c === undefined ? "–" : String(c));

interface Row { name: string; sub?: string; counts: Counts }
interface Tip { x: number; y: number; text: string }

function Matrix({ rows, cols, get, colLabel, colHead, max, caption, onTip }: {
  rows: Row[]; cols: readonly string[]; get: (c: Counts, col: string) => Cell | undefined;
  colLabel: (col: string) => string; colHead: (col: string) => React.ReactNode; max: number; caption: string;
  onTip: (t: Tip | null) => void;
}) {
  return (
    <div className="tablewrap">
      <table className="matrix">
        <caption>{caption}</caption>
        <thead>
          <tr><th scope="col">Area</th><th scope="col" className="numcol">Children</th>{cols.map((c) => <th key={c} scope="col">{colHead(c)}</th>)}</tr>
        </thead>
        <tbody>
          {rows.map((r) => (
            <tr key={r.name}>
              <th scope="row">{r.name}{r.sub && <span className="hint block">{r.sub}</span>}</th>
              <td className="numcol">{fmt(r.counts.children)}</td>
              {cols.map((col) => {
                const v = get(r.counts, col);
                const n = num(v);
                const tip = `${r.name} · ${colLabel(col)}: ${v === "<5" ? "fewer than 5 (hidden to protect privacy)" : `${fmt(v)} children`}`;
                const show = (e: React.MouseEvent | React.FocusEvent) => {
                  const b = (e.currentTarget as HTMLElement).getBoundingClientRect();
                  onTip({ x: b.left + b.width / 2, y: b.top, text: tip });
                };
                return (
                  <td key={col} className={`cell ${v === "<5" ? "supp" : ""}`} tabIndex={0} aria-label={tip}
                    onMouseEnter={show} onFocus={show} onMouseLeave={() => onTip(null)} onBlur={() => onTip(null)}>
                    {n != null && <span className="bar" style={{ width: `${max ? (n / max) * 100 : 0}%` }} />}
                    <span className="cell-val">{fmt(v)}</span>
                  </td>
                );
              })}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function Login({ onSession }: { onSession: (s: Session) => void }) {
  const [u, setU] = useState("");
  const [p, setP] = useState("");
  const [err, setErr] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true); setErr(null);
    try { onSession(await signIn(u.trim(), p)); } catch (x) { setErr((x as Error).message); } finally { setBusy(false); }
  };
  return (
    <section className="card narrow">
      <h2>Supervisor sign-in</h2>
      <p className="hint">Demo accounts (one supervisor, one worker) are listed in the submission notes. Accounts are created by the admin only; there is no self sign-up.</p>
      <form onSubmit={submit} className="login">
        <label>Username<input value={u} onChange={(e) => setU(e.target.value)} autoComplete="username" required /></label>
        <label>Password<input type="password" value={p} onChange={(e) => setP(e.target.value)} autoComplete="current-password" required /></label>
        {err && <p className="hint warn" role="alert">{err}</p>}
        <button className="primary" disabled={busy}>{busy ? "…" : "Sign in"}</button>
      </form>
      <p className="hint">Signed in with Amazon Cognito. The token is kept in this tab's memory only.</p>
    </section>
  );
}

export default function Dashboard() {
  const [session, setSession] = useState<Session | null>(null);
  const [data, setData] = useState<DashboardResponse | null>(null);
  const [err, setErr] = useState<string | null>(null);
  const [period, setPeriod] = useState<string | undefined>(undefined);
  const [ind, setInd] = useState<Indicator>("haz");
  const [mandal, setMandal] = useState<string>("all");
  const [tip, setTip] = useState<Tip | null>(null);

  useEffect(() => {
    if (!session) return;
    if (session.expiresAt < Date.now()) { setSession(null); return; }
    setErr(null);
    dashboard(session.idToken, period)
      .then(({ data }) => setData(data))
      .catch((e) => {
        if (e instanceof ApiError && e.status === 401) { setSession(null); setErr("Session expired. Sign in again."); }
        else setErr("Could not load the dashboard.");
      });
  }, [session, period]);

  if (!session) return <>{err && <p className="hint warn">{err}</p>}<Login onSession={setSession} /></>;
  if (!data) return <section className="card">{err ? <p className="hint warn">{err}</p> : <p>Loading…</p>}</section>;

  const isSup = data.role === "supervisor";
  const mandals = data.mandals.map((m) => m.mandal);
  const mandalRows: Row[] = data.mandals.map((m) => ({ name: m.mandal, sub: `${m.centres} centres`, counts: m.counts }));
  const centreRows: Row[] = data.centres.filter((c) => mandal === "all" || c.mandal === mandal)
    .map((c) => ({ name: c.centre_id, sub: c.mandal, counts: c.counts }));
  const maxOf = (rows: Row[], get: (c: Counts, k: string) => Cell | undefined, cols: readonly string[]) =>
    Math.max(1, ...rows.flatMap((r) => cols.map((k) => num(get(r.counts, k)) ?? 0)));
  const bandGet = (c: Counts, b: string) => c[ind]?.[b];
  const domGet = (c: Counts, d: string) => c.observations_by_domain?.[d];
  const bandHead = (b: string) => {
    const i = BAND_INFO[b as keyof typeof BAND_INFO];
    return <span className={`status ${i.cls}`}><span aria-hidden>{i.icon}</span> {i.label}</span>;
  };
  const total = data.total;
  const review = total && num(total[ind].severe_low) != null && num(total[ind].moderate_low) != null && num(total.children)
    ? Math.round(((num(total[ind].severe_low)! + num(total[ind].moderate_low)!) / num(total.children)!) * 100) : null;

  return (
    <div className="flow">
      <section className="card">
        <div className="row between wrap gap">
          <h2>{isSup ? "District view · Ranga Reddy (synthetic)" : `Centre view · ${session.centre}`}</h2>
          <button onClick={() => { setSession(null); setData(null); }}>Sign out</button>
        </div>
        <p className="hint">Signed in as <strong>{session.username}</strong> ({data.role}). Only centre-level counts are stored in the cloud; no child records. Any count under {data.suppression.threshold} is shown as “&lt;5”, and one extra cell is hidden when needed so it cannot be worked out from the total.</p>
        <div className="filters">
          <label>Month
            <select value={data.period ?? ""} onChange={(e) => setPeriod(e.target.value)}>
              {data.periods.map((p) => <option key={p}>{p}</option>)}
            </select>
          </label>
          <div className="seg" role="group" aria-label="Indicator">
            {(Object.keys(IND_LABEL) as Indicator[]).map((k) => (
              <button key={k} className={k === ind ? "on" : ""} aria-pressed={k === ind} onClick={() => setInd(k)}>{IND_LABEL[k]}</button>
            ))}
          </div>
        </div>
        {total && (
          <div className="tiles">
            <div className="tile"><span className="tile-num">{fmt(total.children)}</span><span className="tile-lbl">children measured</span></div>
            <div className="tile"><span className="tile-num">{data.centres.length}</span><span className="tile-lbl">centres reporting</span></div>
            <div className="tile"><span className="tile-num">{review == null ? "–" : `${review}%`}</span><span className="tile-lbl">{IND_LABEL[ind].toLowerCase()} below −2 SD</span></div>
            <div className="tile"><span className="tile-num">{fmt(total.observations)}</span><span className="tile-lbl">observations logged</span></div>
          </div>
        )}
      </section>

      {isSup && (
        <section className="card">
          <h2>{IND_LABEL[ind]} by mandal</h2>
          <Matrix rows={mandalRows} cols={BANDS} get={bandGet} colLabel={(b) => BAND_INFO[b as keyof typeof BAND_INFO].label} colHead={bandHead}
            max={maxOf(mandalRows, bandGet, BANDS)} caption={`Children per WHO z-score band, ${data.period}. Bars compare counts within this table.`} onTip={setTip} />
        </section>
      )}

      <section className="card">
        <div className="row between wrap gap">
          <h2>{IND_LABEL[ind]} by centre</h2>
          {isSup && (
            <label className="inline">Mandal
              <select value={mandal} onChange={(e) => setMandal(e.target.value)}>
                <option value="all">All</option>
                {mandals.map((m) => <option key={m}>{m}</option>)}
              </select>
            </label>
          )}
        </div>
        <Matrix rows={centreRows} cols={BANDS} get={bandGet} colLabel={(b) => BAND_INFO[b as keyof typeof BAND_INFO].label} colHead={bandHead}
          max={maxOf(centreRows, bandGet, BANDS)} caption={`Hatched cells are suppressed (fewer than 5, or hidden so a small count can't be derived).`} onTip={setTip} />
      </section>

      <section className="card">
        <h2>Observations by development area</h2>
        <Matrix rows={isSup ? mandalRows : centreRows} cols={DOMAINS} get={domGet} colLabel={(d) => DOMAIN_LABEL[d]} colHead={(d) => DOMAIN_LABEL[d]}
          max={maxOf(isSup ? mandalRows : centreRows, domGet, DOMAINS)} caption="Count of observations the workers logged this month in each area." onTip={setTip} />
      </section>

      {tip && <div className="tooltip" role="tooltip" style={{ left: tip.x, top: tip.y }}>{tip.text}</div>}
    </div>
  );
}
