import { describe, expect, it } from "vitest";
import demo from "./demo.json";
import { DEMO_CHILDREN, rosterFor } from "./children";
import { deidentify } from "../lib/deidentify";

describe("synthetic demo children", () => {
  it("come from the seeded generator and are marked synthetic", () => {
    expect(demo.synthetic).toBe(true);
    expect(demo.seed).toBe(2026);
    expect(DEMO_CHILDREN.length).toBeGreaterThan(3);
  });
  it("carry no Aadhaar, phone or parent fields beyond the masking roster", () => {
    const text = JSON.stringify(demo);
    expect(text).not.toMatch(/aadhaar/i);
    expect(text).not.toMatch(/\b\d{4}\s?\d{4}\s?\d{4}\b/);
    expect(text).not.toMatch(/\b[6-9]\d{9}\b/);
  });
  it("use random pseudonymous ids", () => {
    for (const c of DEMO_CHILDREN) expect(c.pid).toMatch(/^p_[0-9a-f]{8}$/);
  });
  it("roster masks every child and caregiver name in free text", () => {
    const c = DEMO_CHILDREN[0];
    const other = DEMO_CHILDREN[1];
    const r = rosterFor(c);
    const out = deidentify(`${c.names.en} played with ${other.names.en}; ${c.caregiver.en} came.`, r.childNames, r.otherNames).text;
    expect(out).not.toContain(c.names.en);
    expect(out).not.toContain(other.names.en);
    expect(out).not.toContain(c.caregiver.en);
    expect(out).toContain("<CHILD>");
  });
});
