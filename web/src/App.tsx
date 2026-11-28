import { useEffect, useState } from "react";
import WorkerFlow from "./pages/WorkerFlow";
import Privacy from "./pages/Privacy";
import Dashboard from "./pages/Dashboard";
import GetApp from "./pages/GetApp";
import type { Lang } from "./lib/api";

type Page = "worker" | "dashboard" | "app" | "privacy";
const PAGES: { id: Page; label: string }[] = [
  { id: "worker", label: "Try the worker flow" },
  { id: "dashboard", label: "Supervisor dashboard" },
  { id: "app", label: "Get the app" },
  { id: "privacy", label: "Privacy" },
];

const fromHash = (): Page => {
  const h = location.hash.replace("#/", "") as Page;
  return PAGES.some((p) => p.id === h) ? h : "worker";
};

function loadLang(): Lang {
  try { const v = localStorage.getItem("lang"); if (v === "en" || v === "te" || v === "hi") return v; } catch { /* ignore */ }
  return "te";
}

export default function App() {
  const [page, setPage] = useState<Page>(fromHash());
  const [lang, setLangState] = useState<Lang>(loadLang());
  useEffect(() => {
    const on = () => setPage(fromHash());
    window.addEventListener("hashchange", on);
    return () => window.removeEventListener("hashchange", on);
  }, []);
  const setLang = (l: Lang) => { setLangState(l); try { localStorage.setItem("lang", l); } catch { /* ignore */ } };

  return (
    <>
      <div className="banner" role="note">Synthetic demo data. No real children or parents.</div>
      <header className="top">
        <a className="brand" href="#/worker"><img src="/logo.png" alt="" width={36} height={36} /> Balamitra</a>
        <nav>
          {PAGES.map((p) => (
            <a key={p.id} href={`#/${p.id}`} className={page === p.id ? "on" : ""}>{p.label}</a>
          ))}
        </nav>
      </header>
      <main lang={lang}>
        {page === "worker" && (
          <>
            <p className="lede">A voice assistant for Anganwadi workers. Speak an observation in Telugu, Hindi or English and get a structured record, a play activity and a message for the parent, without the child's identity ever leaving the phone.</p>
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
