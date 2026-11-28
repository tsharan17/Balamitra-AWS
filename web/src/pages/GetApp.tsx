import { APK_URL } from "./Home";

const RELEASES = "https://github.com/tsharan17/Balamitra-AWS/releases/latest";

export default function GetApp() {
  return (
    <section className="card prose">
      <h2>Get the Android app</h2>
      <p>The Android app is the real tool for Anganwadi workers. It keeps every child record on the phone in an encrypted database and works with no network. When online, it sends only de-identified text to the same cloud API this website uses, and syncs centre-level counts.</p>
      <div className="cta-group start">
        <a className="btn-gold" href={APK_URL}>Download APK (v1.0.0, 41 MB)</a>
        <a className="btn-ghost" href={RELEASES}>All releases ↗</a>
      </div>
      <div className="qr-card">
        <img src="/apk-qr.svg" alt="QR code that downloads the Balamitra APK" width={96} height={96} />
        <div className="qr-text"><strong>Scan to install on Android</strong><span>Opens the same APK download on your phone.</span></div>
      </div>
      <ol>
        <li>On an Android 8.0+ phone, download <code>balamitra-debug.apk</code>.</li>
        <li>Allow “install unknown apps” for your browser when Android asks.</li>
        <li>Open Balamitra and turn on <strong>Demo mode</strong> on the login screen. It loads synthetic children only.</li>
      </ol>
      <p className="hint">This is a debug build for judging, not a Play Store release. It contains synthetic data only. Every result in the app shows which engine produced it: the cloud model or the labelled offline rule-based fallback.</p>
    </section>
  );
}
