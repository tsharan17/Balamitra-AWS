import { useEffect, useState } from "react";
import WorkerFlow from "./pages/WorkerFlow";
import Privacy from "./pages/Privacy";
import type { Lang } from "./lib/api";

type Page = "worker" | "privacy";
const PAGES: { id: Page; label: string }[] = [
  { id: "worker", label: "Try the worker flow" },
  { id: "privacy", label: "How we protect data" },
];

const fromHash = (): Page => (location.hash.replace("#/", "") as Page) || "worker";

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
        {page === "privacy" && <Privacy />}
      </main>
      <footer className="foot">
        Built on AWS (API Gateway, Lambda, Amazon Bedrock) by Sharan Tangalapally &amp; Alle Nithya Hasini, VNR VJIET ·{" "}
        <a href="https://github.com/tsharan17/Balamitra-AWS">Source code</a>
      </footer>
    </>
  );
}
