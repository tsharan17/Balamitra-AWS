// SYNTHETIC DEMO DATA. These children do not exist. Names are common
// Telangana names chosen by the team; ages and measurements are made up.
// Replaced by the seeded generator output (data/generate_synthetic.py) on day 2.

export type Sex = "M" | "F";

export interface DemoChild {
  pid: string;            // random pseudonymous id, the only id that goes to the cloud
  names: { en: string; te: string; hi: string };
  sex: Sex;
  ageMonths: number;
  caregiver: { en: string; te: string; hi: string }; // stays on device; used only for masking
}

export const DEMO_CHILDREN: DemoChild[] = [
  { pid: "p_7f3a91c2", names: { en: "Sravya", te: "శ్రావ్య", hi: "श्राव्या" }, sex: "F", ageMonths: 38,
    caregiver: { en: "Padma", te: "పద్మ", hi: "पद्मा" } },
  { pid: "p_2b8e4d10", names: { en: "Karthik", te: "కార్తీక్", hi: "कार्तिक" }, sex: "M", ageMonths: 44,
    caregiver: { en: "Swapna", te: "స్వప్న", hi: "स्वप्ना" } },
  { pid: "p_c41f0a77", names: { en: "Harika", te: "హారిక", hi: "हारिका" }, sex: "F", ageMonths: 29,
    caregiver: { en: "Manjula", te: "మంజుల", hi: "मंजुला" } },
  { pid: "p_9d06e3b5", names: { en: "Vamshi", te: "వంశీ", hi: "वंशी" }, sex: "M", ageMonths: 52,
    caregiver: { en: "Sunitha", te: "సునీత", hi: "सुनीता" } },
  { pid: "p_51ac8e2f", names: { en: "Pranitha", te: "ప్రణీత", hi: "प्रणीता" }, sex: "F", ageMonths: 47,
    caregiver: { en: "Lavanya", te: "లావణ్య", hi: "लावण्या" } },
  { pid: "p_e8b27c64", names: { en: "Charan", te: "చరణ్", hi: "चरण" }, sex: "M", ageMonths: 34,
    caregiver: { en: "Rajitha", te: "రజిత", hi: "रजिता" } },
];

export function rosterFor(child: DemoChild) {
  const childNames = Object.values(child.names);
  const otherNames = DEMO_CHILDREN.flatMap((c) =>
    c.pid === child.pid ? Object.values(c.caregiver) : [...Object.values(c.names), ...Object.values(c.caregiver)],
  );
  return { childNames, otherNames };
}
