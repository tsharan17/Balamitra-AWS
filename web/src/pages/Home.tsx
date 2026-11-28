import type { ReactNode } from "react";

export const APK_URL = "https://github.com/tsharan17/Balamitra-AWS/releases/latest/download/balamitra-debug.apk";
export const REPO_URL = "https://github.com/tsharan17/Balamitra-AWS";

const I = {
  mic: <><path d="M12 1a3 3 0 0 0-3 3v8a3 3 0 0 0 6 0V4a3 3 0 0 0-3-3z" /><path d="M19 10v2a7 7 0 0 1-14 0v-2" /><line x1="12" y1="19" x2="12" y2="23" /><line x1="8" y1="23" x2="16" y2="23" /></>,
  bars: <><line x1="18" y1="20" x2="18" y2="10" /><line x1="12" y1="20" x2="12" y2="4" /><line x1="6" y1="20" x2="6" y2="14" /></>,
  heart: <path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z" />,
  dots: <><circle cx="18" cy="5" r="3" /><circle cx="6" cy="12" r="3" /><circle cx="18" cy="19" r="3" /><line x1="8.59" y1="13.51" x2="15.42" y2="17.49" /><line x1="15.41" y1="6.51" x2="8.59" y2="10.49" /></>,
  db: <><ellipse cx="12" cy="5" rx="9" ry="3" /><path d="M21 12c0 1.66-4 3-9 3s-9-1.34-9-3" /><path d="M3 5v14c0 1.66 4 3 9 3s9-1.34 9-3V5" /></>,
  shield: <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />,
  down: <path d="M12 16L7 11L8.4 9.55L11 12.15V4H13V12.15L15.6 9.55L17 11L12 16ZM6 20C5.45 20 4.979 19.804 4.587 19.412C4.195 19.02 3.999 18.549 4 18V15H6V18H18V15H20V18C20 18.55 19.804 19.021 19.412 19.413C19.02 19.805 18.549 20.001 18 20H6Z" fill="currentColor" stroke="none" />,
  play: <polygon points="6 4 20 12 6 20 6 4" />,
};

const Svg = ({ children, size = 22 }: { children: ReactNode; size?: number }) => (
  <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true" focusable="false">{children}</svg>
);

const STATS = [
  { n: "35.5%", l: "of children under five in India are stunted (NFHS-5)" },
  { n: "19.3%", l: "are wasted, too thin for their height (NFHS-5)" },
  { n: "~14 lakh", l: "Anganwadi centres across India (MWCD)" },
  { n: "3", l: "languages a worker can speak in: Telugu, Hindi, English" },
];

const FEATURES = [
  { icon: I.mic, t: "Multilingual voice notes", d: "The worker speaks one sentence in Telugu, Hindi or English. The phone masks every name first, then Gemma 3 27B on Amazon Bedrock turns the note into foods, measurements and observations. A weight is kept only if it was actually said." },
  { icon: I.bars, t: "WHO growth check", d: "Weight-for-age, height-for-age and weight-for-height z-scores from the WHO Child Growth Standards (2006) LMS tables, with colour bands that always carry a text label. Tested against WHO reference values." },
  { icon: I.heart, t: "Warm parent messages", d: "A short, non-diagnostic message in the parent's language with one home tip using everyday foods. A guardrail blocks diagnostic or alarming words in all three languages." },
  { icon: I.dots, t: "Connect the dots", d: "Reads the child's last observations, names the pattern it sees and cites which numbered notes support it, then suggests one play activity. The worker decides: do it, change it or skip it." },
  { icon: I.db, t: "Works offline", d: "The Android app keeps records in an encrypted database on the phone. With no network it falls back to keyword rules and says so: every result shows which engine produced it." },
  { icon: I.shield, t: "Private by design", d: "The child's name never leaves the phone. The cloud stores only centre-level counts, and any count under 5 is hidden on the supervisor dashboard so no child can be singled out." },
];

const AWS = [
  ["Amazon Bedrock", "Gemma 3 27B for notes, patterns and parent messages"],
  ["AWS Lambda", "Five small Python functions, nothing runs when idle"],
  ["Amazon API Gateway", "HTTPS API with throttling and Cognito JWT checks"],
  ["Amazon DynamoDB", "Monthly centre counts only, no child records"],
  ["Amazon Cognito", "Worker and supervisor sign-in, centre from the token"],
  ["AWS Amplify Hosting", "This website, over HTTPS"],
];

export default function Home() {
  return (
    <>
      <section className="hero">
        <p className="eyebrow">బాలమిత్ర · Campus to Cloud Hackathon, AWS</p>
        <h1>Empowering Anganwadi Workers with <span>Empathy &amp; Voice</span></h1>
        <p className="hero-sub">
          Built for the Anganwadi workers who look after India's youngest children. Speak a note in your own language,
          get a WHO growth check, a play activity and a warm message for the parent, without the child's identity ever leaving the phone.
        </p>
        <div className="cta-group">
          <a className="btn-gold" href="#/worker"><Svg size={20}>{I.play}</Svg>Try the live demo</a>
          <a className="btn-ghost" href={APK_URL}><Svg size={20}>{I.down}</Svg>Download APK <span className="btn-note">(v1.0.0, 41 MB)</span></a>
          <a className="btn-ghost" href={REPO_URL} target="_blank" rel="noopener noreferrer">View source code ↗</a>
        </div>
        <div className="qr-card">
          <img src="/apk-qr.svg" alt="QR code that downloads the Balamitra APK" width={96} height={96} />
          <div className="qr-text">
            <strong>Scan to install on Android</strong>
            <span>Point your phone camera here to download the APK, then open it and tap Demo mode.</span>
          </div>
        </div>
      </section>

      <section className="stats-grid" aria-label="Why it matters">
        {STATS.map((s) => (
          <div className="stat-card" key={s.n}>
            <div className="stat-number">{s.n}</div>
            <div className="stat-label">{s.l}</div>
          </div>
        ))}
      </section>

      <section className="features">
        <h2 className="section-title">Core capabilities</h2>
        <div className="feature-grid">
          {FEATURES.map((f) => (
            <div className="feature-card" key={f.t}>
              <div className="feature-icon"><Svg>{f.icon}</Svg></div>
              <h3>{f.t}</h3>
              <p>{f.d}</p>
            </div>
          ))}
        </div>
      </section>

      <section className="features">
        <h2 className="section-title">Running on AWS</h2>
        <p className="section-sub">Serverless end to end in ap-southeast-2, so it costs almost nothing when nobody is using it.</p>
        <div className="aws-grid">
          {AWS.map(([n, d]) => (
            <div className="aws-item" key={n}><strong>{n}</strong><span>{d}</span></div>
          ))}
        </div>
        <p className="section-sub small">A hackathon prototype with synthetic data. It does not diagnose and is not connected to any government system.</p>
      </section>
    </>
  );
}
