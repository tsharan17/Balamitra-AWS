// OFFLINE RULE-BASED FALLBACK (keyword matching, no AI).
// Used only when the cloud API is unreachable or returns an error.
// Same approach as the Android app's offline parser; results are labelled as such.
import type { Domain, ObservationRecord } from "./api";

const FOODS: [string, RegExp][] = [
  ["Rice", /rice|అన్నం|బియ్యం|चावल|भात/i],
  ["Dal", /\bdal\b|daal|పప్పు|दाल/i],
  ["Egg", /\beggs?\b|గుడ్డు|కోడిగుడ్డు|अंडा|अंडे/i],
  ["Milk", /\bmilk\b|పాలు|दूध/i],
  ["Banana", /banana|అరటి|केला/i],
  ["Ragi malt", /ragi|రాగి|रागी/i],
  ["Khichdi", /khichdi|కిచిడీ|खिचड़ी|खिचडी/i],
  ["Roti", /roti|chapati|రొట్టె|చపాతీ|रोटी/i],
  ["Upma", /upma|ఉప్మా|उपमा/i],
  ["Vegetables", /vegetable|కూరగాయ|सब्ज़ी|सब्जी/i],
];

const DOMAINS: [Domain, RegExp, string][] = [
  ["MOTOR", /block|stack|run|jump|climb|draw|crayon|బ్లాక|పేర్చ|పరిగె|గెంత|దూక|గీస|ब्लॉक|दौड़|कूद|चित्र/i, "Motor activity observed"],
  ["SOCIO_EMOTIONAL", /share|friend|play(ed)? with|పంచు|స్నేహ|दोस्त|बाँट|बांट/i, "Played or shared with other children"],
  ["LANGUAGE_COGNITIVE", /colou?r|rhyme|song|sing|count|word|రంగు|పాట|లెక్క|रंग|कविता|गाना|गिन/i, "Language or thinking activity observed"],
  ["SELF_CARE", /wash|toilet|ate by|self|చేతులు కడ|खुद|हाथ धो/i, "Self-care activity observed"],
];

const WEIGHT = /(\d+(?:\.\d+)?)\s*(?:kg|kgs|kilo|kilos|కిలో|కేజీ|किलो)/i;
const HEIGHT = /(\d+(?:\.\d+)?)\s*(?:cm|సెం|सेमी)/i;

export function offlineParse(text: string): ObservationRecord {
  const foods = FOODS.filter(([, re]) => re.test(text)).map(([name]) => name);
  const hits = DOMAINS.filter(([, re]) => re.test(text));
  const w = text.match(WEIGHT);
  const h = text.match(HEIGHT);
  const observations = hits.length
    ? hits.map(([domain, , label]) => ({ text_en: label, text_local: text.trim().slice(0, 200), domain }))
    : text.trim() ? [{ text_en: "Observation recorded (not classified offline)", text_local: text.trim().slice(0, 200), domain: "LANGUAGE_COGNITIVE" as Domain }] : [];
  return {
    foods,
    weight_kg: w ? Number(w[1]) : null,
    height_cm: h ? Number(h[1]) : null,
    observations,
    primary_domain: hits[0]?.[0] ?? null,
    confidence: hits.length || foods.length ? 0.5 : 0.2,
  };
}
