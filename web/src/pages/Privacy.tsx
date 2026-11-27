export default function Privacy() {
  return (
    <div className="flow prose">
      <section className="card">
        <h2>How we protect children's data</h2>
        <p>Balamitra is built for Anganwadi workers who record observations about very young children. That data is sensitive, so our rule is simple: <strong>identifiable data never leaves the worker's phone.</strong></p>
      </section>

      <section className="card">
        <h3>What stays on the phone</h3>
        <ul>
          <li>Children's names, parents' names and any photos.</li>
          <li>The full history of observations.</li>
          <li>Kept in an encrypted database on the phone (Android app).</li>
        </ul>
        <h3>What we never collect</h3>
        <ul>
          <li>No Aadhaar numbers. No face images. No phone numbers.</li>
        </ul>
      </section>

      <section className="card">
        <h3>What goes to the cloud, and only when online</h3>
        <ol>
          <li>Before anything is sent, the phone replaces the child's name with <code>&lt;CHILD&gt;</code> and other names with <code>&lt;PERSON&gt;</code>. Phone numbers, ID numbers, e-mails and dates are removed too. You can watch this happen in the “What leaves this device” box on the worker demo.</li>
          <li>The request carries only: the masked note, a random pseudonymous ID, age in months and sex.</li>
          <li>The server masks the text again, as a second check, then asks the AI model (Amazon Bedrock) to structure it.</li>
          <li>Every AI answer passes a safety guardrail: diagnostic labels such as “autism” or “malnourished” are rewritten into observation and referral language. Balamitra never diagnoses.</li>
          <li>The answer comes back with <code>&lt;CHILD&gt;</code>; the phone puts the name back locally.</li>
        </ol>
      </section>

      <section className="card">
        <h3>What the cloud stores</h3>
        <ul>
          <li>No notes, no transcripts, no AI output.</li>
          <li>Only centre-level counts for supervisors (for example, how many children are in each growth band). Any number below 5 is shown as “&lt;5”, so no single child can be picked out.</li>
          <li>Logs hold only a request ID, status and response time. No request bodies, no IP addresses.</li>
        </ul>
      </section>

      <section className="card">
        <h3>Where it runs</h3>
        <p>On AWS in the Asia Pacific (Sydney) region, because that is where the AWS Free plan places India-based accounts. The AI model (Gemma 3 27B on Amazon Bedrock) runs in the same region. For a real state rollout, the same template deploys to Mumbai or Hyderabad with one setting changed.</p>
        <h3>Demo data</h3>
        <p>Every child on this site is synthetic. No real child or parent data is used anywhere.</p>
        <p className="hint">This page describes our technical design. It is not legal advice.</p>
      </section>
    </div>
  );
}
