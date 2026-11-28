import { useEffect, useState } from "react";
import Home, { REPO_URL } from "./pages/Home";
import WorkerFlow from "./pages/WorkerFlow";
import Privacy from "./pages/Privacy";
import Dashboard from "./pages/Dashboard";
import GetApp from "./pages/GetApp";
import type { Lang } from "./lib/api";

type Page = "home" | "worker" | "dashboard" | "app" | "privacy";

const ICONS: Record<Page, string> = {
  home: "M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z",
  worker: "M12 14a3 3 0 0 0 3-3V5a3 3 0 0 0-6 0v6a3 3 0 0 0 3 3zm5.3-3a5.3 5.3 0 0 1-10.6 0H5a7 7 0 0 0 6 6.92V21h2v-3.08A7 7 0 0 0 19 11h-1.7z",
  dashboard: "M19 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V5a2 2 0 0 0-2-2zM9 17H7v-7h2v7zm4 0h-2V7h2v10zm4 0h-2v-4h2v4z",
  app: "M17 1H7a2 2 0 0 0-2 2v18a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V3a2 2 0 0 0-2-2zm0 18H7V5h10v14z",
  privacy: "M12 1 3 5v6c0 5.55 3.84 10.74 9 12 5.16-1.26 9-6.45 9-12V5l-9-4zm0 10.99h7c-.53 4.12-3.28 7.79-7 8.94V12H5V6.3l7-3.11v8.8z",
};

const PAGES: { id: Page; label: string; short: string }[] = [
  { id: "home", label: "Home", short: "Home" },
  { id: "worker", label: "Worker demo", short: "Observe" },
  { id: "dashboard", label: "Supervisor dashboard", short: "Dashboard" },
  { id: "app", label: "Get the app", short: "App" },
  { id: "privacy", label: "Privacy", short: "Privacy" },
];

const fromHash = (): Page => {
  const h = location.hash.replace("#/", "") as Page;
  return PAGES.some((p) => p.id === h) ? h : "home";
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
      <header className="site-header">
        <div className="container header-content">
          <a href="#/home" className="brand">
            <img src="/logo.png" alt="" width={46} height={46} />
            <span>
              <span className="brand-title">Balamitra</span>
              <span className="brand-tag">v1.0.0</span>
            </span>
          </a>
          <a href={REPO_URL} target="_blank" rel="noopener noreferrer" className="btn-ghost btn-sm">GitHub repo ↗</a>
        </div>
        <nav className="container tabs" aria-label="Sections">
          {PAGES.map((p) => (
            <a key={p.id} href={`#/${p.id}`} className={page === p.id ? "on" : ""} aria-current={page === p.id ? "page" : undefined}>
              <span className="tab-ico"><Icon d={ICONS[p.id]} /></span>
              <span className="tab-long">{p.label}</span>
              <span className="tab-short">{p.short}</span>
            </a>
          ))}
        </nav>
      </header>
      <div className="container"><p className="banner" role="note">Synthetic demo data only · no real children or parents</p></div>
      <main className="container" lang={page === "worker" ? lang : undefined}>
        {page === "home" && <Home />}
        {page === "worker" && (
          <div className="page">
            <h1 className="page-title">Worker demo</h1>
            <p className="lede">Speak an observation in Telugu, Hindi or English and get a structured record, a play activity and a message for the parent, without the child's identity ever leaving the phone.</p>
            <WorkerFlow lang={lang} setLang={setLang} />
          </div>
        )}
        {page === "dashboard" && <div className="page"><Dashboard /></div>}
        {page === "app" && <div className="page"><GetApp /></div>}
        {page === "privacy" && <div className="page"><Privacy /></div>}
      </main>
      <footer className="site-footer">
        <div className="container">
          <p>Built on AWS by Sharan Tangalapally &amp; Alle Nithya Hasini, VNR VJIET, with empathy for grassroots child care in India.</p>
          <p>Based on the original <a href="https://github.com/nithyahasinialle-rgb/Balamitra" target="_blank" rel="noopener noreferrer">Balamitra app</a> · <a href={REPO_URL} target="_blank" rel="noopener noreferrer">Source code</a> · MIT licence</p>
        </div>
      </footer>
    </>
  );
}
