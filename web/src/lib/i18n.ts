import type { Domain, Lang } from "./api";

export const LANG_LABEL: Record<Lang, string> = { te: "తెలుగు", hi: "हिंदी", en: "English" };

export const DOMAIN_LABEL: Record<Domain, Record<Lang, string>> = {
  MOTOR: { en: "Motor", te: "శారీరక కదలికలు", hi: "शारीरिक गतिविधि" },
  LANGUAGE_COGNITIVE: { en: "Language & thinking", te: "భాష & ఆలోచన", hi: "भाषा और सोच" },
  SOCIO_EMOTIONAL: { en: "Social & emotional", te: "సామాజిక & భావోద్వేగ", hi: "सामाजिक और भावनात्मक" },
  SELF_CARE: { en: "Self-care", te: "స్వీయ సంరక్షణ", hi: "स्व-देखभाल" },
};

export const T = {
  pickChild: { en: "1. Pick a child", te: "1. పిల్లవాడిని ఎంచుకోండి", hi: "1. बच्चा चुनें" },
  speak: { en: "2. Speak or type what you saw today", te: "2. ఈరోజు చూసింది చెప్పండి లేదా టైప్ చేయండి", hi: "2. आज जो देखा, बोलें या लिखें" },
  mic: { en: "Tap to speak", te: "మాట్లాడటానికి నొక్కండి", hi: "बोलने के लिए दबाएँ" },
  stop: { en: "Stop", te: "ఆపండి", hi: "रोकें" },
  samples: { en: "Try a sample note", te: "నమూనా గమనిక", hi: "नमूना नोट" },
  send: { en: "Create record", te: "రికార్డు తయారు చేయండి", hi: "रिकॉर्ड बनाएँ" },
  record: { en: "3. Structured record", te: "3. నమోదు", hi: "3. रिकॉर्ड" },
  growth: { en: "Growth check (WHO standards)", te: "పెరుగుదల తనిఖీ (WHO ప్రమాణాలు)", hi: "विकास जाँच (WHO मानक)" },
  activity: { en: "4. Connect the dots", te: "4. గమనికలను కలిపి చూడండి", hi: "4. कड़ियाँ जोड़ें" },
  findPatterns: { en: "Find patterns in recent visits", te: "ఇటీవలి గమనికల్లో నమూనాలు చూడండి", hi: "हाल के अवलोकनों में पैटर्न देखें" },
  suggestion: { en: "Suggested for next week", te: "వచ్చే వారానికి సూచన", hi: "अगले हफ़्ते के लिए सुझाव" },
  parent: { en: "5. Message for the parent", te: "5. తల్లిదండ్రులకు సందేశం", hi: "5. माता-पिता के लिए संदेश" },
  makeMsg: { en: "Write parent message", te: "సందేశం రాయండి", hi: "संदेश लिखें" },
  foods: { en: "Foods eaten", te: "తిన్న ఆహారం", hi: "खाया गया भोजन" },
  weight: { en: "Weight", te: "బరువు", hi: "वज़न" },
  height: { en: "Height", te: "ఎత్తు", hi: "लंबाई" },
  notSpoken: { en: "not mentioned", te: "చెప్పలేదు", hi: "नहीं बताया" },
  observations: { en: "Observations", te: "గమనికలు", hi: "अवलोकन" },
  do: { en: "DO", te: "చేయండి", hi: "करें" },
  change: { en: "CHANGE", te: "మార్చండి", hi: "बदलें" },
  skip: { en: "SKIP", te: "వదిలేయండి", hi: "छोड़ें" },
};

export const t = (key: keyof typeof T, lang: Lang) => T[key][lang];

export const SAMPLES: Record<Lang, string[]> = {
  te: [
    "{name} ఈరోజు అన్నం, పప్పు, కోడిగుడ్డు తిన్నది. బరువు 12.4 కిలోలు. ఆరు బ్లాకులు పేర్చింది, స్నేహితులతో బొమ్మలు పంచుకుంది.",
    "{name} రాగి జావ తాగింది. రంగులు గుర్తించింది కానీ పాట పాడటానికి సిగ్గుపడింది. అమ్మ {caregiver} ఫోన్ 9876543210.",
  ],
  hi: [
    "{name} ने आज खिचड़ी और केला खाया। वज़न 11.8 किलो। रंग पहचाने और कविता गाई।",
    "{name} आज दौड़ा और कूदा, पर क्रेयॉन ठीक से नहीं पकड़ पाया। माँ {caregiver} जी आई थीं।",
  ],
  en: [
    "{name} ate ragi malt and banana today. Weight 13.1 kg, height 96 cm. Stacked six blocks and shared crayons.",
    "{name} was quiet today, did not join the rhyme, ate only half the khichdi. Mother {caregiver} said she slept late.",
  ],
};
