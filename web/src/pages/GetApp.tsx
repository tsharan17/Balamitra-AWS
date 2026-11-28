const RELEASES = "https://github.com/tsharan17/Balamitra-AWS/releases/latest";

export default function GetApp() {
  return (
    <section className="card prose">
      <h2>Get the Android app</h2>
      <p>The Android app is the real tool for Anganwadi workers. It keeps every child record on the phone in an encrypted database and works with no network. When online, it sends only de-identified text to the same cloud API this website uses, and syncs centre-level counts.</p>
      <p><a className="primary linkbtn" href={RELEASES}>Download the APK from GitHub Releases</a></p>
      <ol>
        <li>On an Android 8.0+ phone, open the link above and download <code>balamitra-debug.apk</code>.</li>
        <li>Allow “install unknown apps” for your browser when Android asks.</li>
        <li>Open Balamitra and turn on <strong>Demo mode</strong> on the login screen. It loads synthetic children only.</li>
      </ol>
      <p className="hint">This is a debug build for judging, not a Play Store release. It contains synthetic data only. Every result in the app shows which engine produced it: the cloud model or the labelled offline rule-based fallback.</p>
    </section>
  );
}
