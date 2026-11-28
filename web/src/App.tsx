import { useEffect, useState } from "react";
import WorkerFlow from "./pages/WorkerFlow";
import Privacy from "./pages/Privacy";
import Dashboard from "./pages/Dashboard";
import GetApp from "./pages/GetApp";
import type { Lang } from "./lib/api";

type Page = "worker" | "dashboard" | "app" | "privacy";

// Material icon paths (same icons as the Android bottom bar where they exist).
const ICONS: Record<Page, string> = {
  worker: "M12 14a3 3 0 0 0 3-3V5a3 3 0 0 0-6 0v6a3 3 0 0 0 3 3zm5.3-3a5.3 5.3 0 0 1-10.6 0H5a7 7 0 0 0 6 6.92V21h2v-3.08A7 7 0 0 0 19 11h-1.7z",
  dashboard: "M19 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V5a2 2 0 0 0-2-2zM9 17H7v-7h2v7zm4 0h-2V7h2v10zm4 0h-2v-4h2v4z",
  app: "M17 1H7a2 2 0 0 0-2 2v18a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V3a2 2 0 0 0-2-2zm0 18H7V5h10v14z",
  privacy: "M12 1 3 5v6c0 5.55 3.84 10.74 9 12 5.16-1.26 9-6.45 9-12V5l-9-4zm0 10.99h7c-.53 4.12-3.28 7.79-7 8.94V12H5V6.3l7-3.11v8.8z",
};

const PAGES: { id: Page; label: string; short: string }[] = [
  { id: "worker", label: "Worker flow", short: "Observe" },
  { id: "dashboard", label: "Supervisor dashboard", short: "Dashboard" },
  { id: "app", label: "Get the app", short: "App" },
  { id: "privacy", label: "Privacy", short: "Privacy" },
];

const fromHash = (): Page => {
  const h = location.hash.replace("#/", "") as Page;
  return PAGES.some((p) => p.id === h) ? h : "worker";
};

function loadLang(): Lang {
  try { const v = localStorage.getItem("lang"); if (v === "en" || v === "te" || v === "hi") return v; } catch { /* ignore */ }
  return "te";
}

const Icon = ({ d }: { d: string }) => (
  <svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true" focusable="false"><path d={d} fill="currentColor" /></svg>
);

export default function App() {
  const [page, setPage] = useState<Page>(fromHash());
  const [lang, setLangState] = useState<Lang>(loadLang());
  useEffect(() => {
    const on = () => { setPage(fromHash()); window.scrollTo(0, 0); };
    window.addEventListener("hashchange", on);
    return () => window.removeEventListener("hashchange", on);
  }, []);
  const setLang = (l: Lang) => { setLangState(l); try { localStorage.setItem("lang", l); } catch { /* ignore */ } };

  return (
    <>
      <header className="appbar">
        <div className="appbar-in">
          <a className="brand" href="#/worker">
            <img src="/logo.png" alt="" width={40} height={40} />
            <span>
              <span className="brand-name">BALAMITRA</span>
              <span className="brand-tag">Understand every child. Know what to do next.</span>
            </span>
          </a>
          <nav className="tabs" aria-label="Sections">
            {PAGES.map((p) => (
              <a key={p.id} href={`#/${p.id}`} className={page === p.id ? "on" : ""} aria-current={page === p.id ? "page" : undefined}>
                <span className="tab-ico"><Icon d={ICONS[p.id]} /></span>
                <span className="tab-long">{p.label}</span>
                <span className="tab-short">{p.short}</span>
              </a>
            ))}
          </nav>
        </div>
        <div className="banner" role="note">Synthetic demo data · no real children or parents</div>
      </header>
      <main lang={lang}>
        {page === "worker" && (
          <>
            <p className="lede">Speak an observation in Telugu, Hindi or English and get a structured record, a play activity and a message for the parent, without the child's identity ever leaving the phone.</p>
            <WorkerFlow lang={lang} setLang={setLang} />
          </>
        )}
        {page === "dashboard" && <Dashboard />}
        {page === "app" && <GetApp />}
        {page === "privacy" && <Privacy />}
      </main>
      <footer className="foot">
        Built on AWS (Amplify, API Gateway, Lambda, Amazon Bedrock, DynamoDB, Cognito) by Sharan Tangalapally &amp; Alle Nithya Hasini, VNR VJIET ·{" "}
        <a href="https://github.com/tsharan17/Balamitra-AWS">Source code</a>
      </footer>
    </>
  );
}
