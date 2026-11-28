// Small play-activity library (low-cost materials found in any Anganwadi).
// Suggestion = next activity in the domain the observation points to.
// The worker always decides: DO it, CHANGE to another, or SKIP.
import type { Domain, Lang } from "./api";

export interface Activity { id: string; domain: Domain; minMonths: number; text: Record<Lang, string> }

export const ACTIVITIES: Activity[] = [
  { id: "i1", domain: "SOCIO_EMOTIONAL", minMonths: 6, text: {
    en: "Peek-a-boo with a cloth: hide your face, then show it and smile; let the child pull the cloth.",
    te: "గుడ్డతో దాగుడుమూతలు: ముఖం దాచి, తర్వాత చూపించి నవ్వండి; గుడ్డను పిల్లలే లాగనివ్వండి.",
    hi: "कपड़े से छुपन-छुपाई: चेहरा छिपाएँ, फिर दिखाकर मुस्कुराएँ; बच्चे को कपड़ा खींचने दें." } },
  { id: "i2", domain: "LANGUAGE_COGNITIVE", minMonths: 6, text: {
    en: "Hold up a cup, a spoon and a ball one by one; say each name slowly and let the child touch it.",
    te: "గ్లాసు, చెంచా, బంతిని ఒక్కొక్కటిగా చూపించి, పేరు నెమ్మదిగా చెప్పి, పిల్లలను తాకనివ్వండి.",
    hi: "कप, चम्मच और गेंद एक-एक करके दिखाएँ; हर नाम धीरे बोलें और बच्चे को छूने दें." } },
  { id: "i3", domain: "MOTOR", minMonths: 9, text: {
    en: "Roll a ball slowly to the child and encourage them to push it back.",
    te: "బంతిని నెమ్మదిగా పిల్లల వైపు దొర్లించి, తిరిగి తోయమని ప్రోత్సహించండి.",
    hi: "गेंद धीरे से बच्चे की ओर लुढ़काएँ और उसे वापस धकेलने के लिए उत्साहित करें." } },
  { id: "m1", domain: "MOTOR", minMonths: 24, text: {
    en: "Stack 5–6 empty matchboxes or steel tumblers into a tower, then knock it down and rebuild.",
    te: "5–6 ఖాళీ అగ్గిపెట్టెలు లేదా స్టీల్ గ్లాసులతో గోపురం కట్టి, పడగొట్టి మళ్లీ కట్టించండి.",
    hi: "5–6 खाली माचिस की डिब्बियों या स्टील के गिलासों से मीनार बनवाएँ, गिराएँ और फिर बनवाएँ." } },
  { id: "m2", domain: "MOTOR", minMonths: 30, text: {
    en: "Draw a chalk line on the floor; child walks on it, then hops along it.",
    te: "నేలపై సుద్దతో గీత గీసి, దానిపై నడిపించి, తర్వాత గెంతించండి.",
    hi: "फ़र्श पर चॉक से रेखा खींचें; बच्चा उस पर चले, फिर कूदे." } },
  { id: "m3", domain: "MOTOR", minMonths: 36, text: {
    en: "Tear old newspaper into strips and stick them on a drawing with rice paste.",
    te: "పాత పేపర్‌ను ముక్కలుగా చించి, అన్నం ముద్దతో బొమ్మపై అతికించండి.",
    hi: "पुराने अख़बार की पट्टियाँ फाड़कर चावल के लेप से चित्र पर चिपकाएँ." } },
  { id: "l1", domain: "LANGUAGE_COGNITIVE", minMonths: 24, text: {
    en: "Show 3 vegetables; name each, then ask the child to hand you one by name.",
    te: "3 కూరగాయలు చూపించి పేర్లు చెప్పండి, తర్వాత పేరు చెప్పి ఒకటి ఇవ్వమనండి.",
    hi: "3 सब्ज़ियाँ दिखाकर नाम बताएँ, फिर नाम लेकर एक माँगें." } },
  { id: "l2", domain: "LANGUAGE_COGNITIVE", minMonths: 30, text: {
    en: "Sort bangles or bottle caps by colour into two bowls and name the colours.",
    te: "గాజులు లేదా సీసా మూతలను రంగుల వారీగా రెండు గిన్నెల్లో వేరుచేసి రంగుల పేర్లు చెప్పించండి.",
    hi: "चूड़ियाँ या ढक्कन रंग के हिसाब से दो कटोरियों में अलग करवाएँ और रंगों के नाम बुलवाएँ." } },
  { id: "l3", domain: "LANGUAGE_COGNITIVE", minMonths: 36, text: {
    en: "Sing a counting rhyme while the child counts stones from 1 to 5.",
    te: "లెక్కల పాట పాడుతూ పిల్లలతో 1 నుండి 5 వరకు రాళ్లు లెక్కపెట్టించండి.",
    hi: "गिनती वाली कविता गाते हुए बच्चे से 1 से 5 तक कंकड़ गिनवाएँ." } },
  { id: "s1", domain: "SOCIO_EMOTIONAL", minMonths: 24, text: {
    en: "Roll a ball between two children; each says the other's name before rolling.",
    te: "ఇద్దరు పిల్లల మధ్య బంతి దొర్లించండి; దొర్లించే ముందు ఒకరి పేరు ఒకరు చెప్పాలి.",
    hi: "दो बच्चों के बीच गेंद लुढ़काएँ; लुढ़काने से पहले एक-दूसरे का नाम बोलें." } },
  { id: "s2", domain: "SOCIO_EMOTIONAL", minMonths: 36, text: {
    en: "Pretend 'kitchen' play in pairs: one cooks, one serves, then swap.",
    te: "జంటగా 'వంటిల్లు' ఆట: ఒకరు వండాలి, ఒకరు వడ్డించాలి, తర్వాత మారాలి.",
    hi: "जोड़ी में 'रसोई' का खेल: एक पकाए, एक परोसे, फिर बदलें." } },
  { id: "c1", domain: "SELF_CARE", minMonths: 24, text: {
    en: "Hand-washing song before the meal; child washes and dries hands alone.",
    te: "భోజనానికి ముందు చేతులు కడుక్కునే పాట; పిల్లలు సొంతంగా చేతులు కడిగి తుడుచుకోవాలి.",
    hi: "खाने से पहले हाथ धोने का गाना; बच्चा खुद हाथ धोकर पोंछे." } },
  { id: "c2", domain: "SELF_CARE", minMonths: 36, text: {
    en: "Child puts on own slippers and keeps the plate back after eating.",
    te: "పిల్లలు సొంతంగా చెప్పులు వేసుకుని, తిన్న తర్వాత ప్లేటు తిరిగి పెట్టాలి.",
    hi: "बच्चा खुद चप्पल पहने और खाने के बाद थाली वापस रखे." } },
];

export function activitiesFor(domain: Domain | null, ageMonths: number): Activity[] {
  const fit = ACTIVITIES.filter((a) => a.minMonths <= ageMonths);
  const inDomain = fit.filter((a) => a.domain === (domain ?? "LANGUAGE_COGNITIVE"));
  return [...inDomain, ...fit.filter((a) => !inDomain.includes(a))];
}
