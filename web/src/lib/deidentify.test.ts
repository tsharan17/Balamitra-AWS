import { describe, expect, it } from "vitest";
import { deidentify, reidentify } from "./deidentify";

const kid = ["Sravya", "శ్రావ్య", "श्राव्या"];
const others = ["Padma", "పద్మ", "Karthik"];
const d = (t: string) => deidentify(t, kid, others).text;

describe("deidentify (browser)", () => {
  it("masks roster names in three scripts, with Telugu suffixes", () => {
    expect(d("Sravya ate rice")).toBe("<CHILD> ate rice");
    expect(d("శ్రావ్యకి పాలు ఇచ్చాము")).toBe("<CHILD>కి పాలు ఇచ్చాము");
    expect(d("श्राव्या ने केला खाया")).toBe("<CHILD> ने केला खाया");
    expect(d("Karthik and Sravya shared toys")).toBe("<PERSON> and <CHILD> shared toys");
    expect(d("పద్మ వచ్చారు")).toBe("<PERSON> వచ్చారు");
  });
  it("does not mask inside other words", () => {
    expect(d("Sravyasri played")).toBe("Sravyasri played");
  });
  it("masks phones, ids, emails, dates but keeps measurements", () => {
    expect(deidentify("call +91 98765 43210").text).toBe("call <PHONE>");
    expect(deidentify("aadhaar 1234 5678 9012").text).toBe("aadhaar <ID>");
    expect(deidentify("a@b.co on 12/03/2022").text).toBe("<EMAIL> on <DATE>");
    expect(deidentify("weight 12.4 kg height 94 cm").text).toBe("weight 12.4 kg height 94 cm");
  });
  it("masks unknown names introduced by phrases", () => {
    expect(deidentify("mother Lakshmi came").text).toBe("mother <PERSON> came");
    expect(deidentify("నా పేరు సునీత").text).toBe("నా పేరు <PERSON>");
    expect(deidentify("Rani garu brought her").text).toBe("<PERSON> garu brought her");
    expect(deidentify("the mother is happy").text).toBe("the mother is happy");
  });
  it("puts the name back only on the device", () => {
    expect(reidentify("<CHILD> ate well. <CHILD> smiled.", "Sravya")).toBe("Sravya ate well. Sravya smiled.");
  });
});
