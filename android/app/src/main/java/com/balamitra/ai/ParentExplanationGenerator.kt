package com.balamitra.ai

import com.balamitra.core.model.DevelopmentDomain
import com.balamitra.core.model.Language

/**
 * OFFLINE TEMPLATE (no AI). Used only when the cloud model cannot be reached.
 * It repeats what was actually recorded today and adds a fixed home tip for that
 * development area. Labelled as a template wherever it is shown.
 */
object ParentExplanationGenerator {
    const val ENGINE_LABEL = "Offline template (no AI)"

    fun generateExplanation(
        childName: String,
        targetLanguage: Language,
        lastObservation: String?,
        domain: DevelopmentDomain?
    ): Pair<String, String> {
        val obs = lastObservation?.takeIf { it.isNotBlank() }
        val message = when (targetLanguage) {
            Language.TELUGU -> if (obs != null) "ఈరోజు అంగన్‌వాడీలో $childName గురించి నమోదు: \"$obs\"." else "ఈరోజు $childName అంగన్‌వాడీకి వచ్చారు."
            Language.HINDI -> if (obs != null) "आज आंगनवाड़ी में $childName के बारे में दर्ज किया गया: \"$obs\"." else "आज $childName आंगनवाड़ी आए।"
            Language.ENGLISH -> if (obs != null) "Today at the Anganwadi we noted for $childName: \"$obs\"." else "$childName came to the Anganwadi today."
        }
        val tip = when (domain ?: DevelopmentDomain.LANGUAGE_COGNITIVE) {
            DevelopmentDomain.MOTOR -> mapOf(
                Language.ENGLISH to "At home: let the child stack steel tumblers or matchboxes for 5 minutes.",
                Language.TELUGU to "ఇంట్లో: 5 నిమిషాలు స్టీల్ గ్లాసులు లేదా అగ్గిపెట్టెలు పేర్చనివ్వండి.",
                Language.HINDI to "घर पर: 5 मिनट स्टील के गिलास या माचिस की डिब्बियाँ जमाने दें।")
            DevelopmentDomain.LANGUAGE_COGNITIVE -> mapOf(
                Language.ENGLISH to "At home: name three things in the kitchen and ask the child to point to each.",
                Language.TELUGU to "ఇంట్లో: వంటింట్లో మూడు వస్తువుల పేర్లు చెప్పి, ఒక్కొక్కటి చూపించమనండి.",
                Language.HINDI to "घर पर: रसोई की तीन चीज़ों के नाम बताएँ और बच्चे से हर एक की ओर इशारा करवाएँ।")
            DevelopmentDomain.SOCIO_EMOTIONAL -> mapOf(
                Language.ENGLISH to "At home: play a turn-taking game, like rolling a ball back and forth.",
                Language.TELUGU to "ఇంట్లో: బంతిని ఒకరికొకరు దొర్లించే వంతుల ఆట ఆడండి.",
                Language.HINDI to "घर पर: बारी-बारी वाला खेल खेलें, जैसे गेंद आगे-पीछे लुढ़काना।")
            DevelopmentDomain.SELF_CARE -> mapOf(
                Language.ENGLISH to "At home: let the child wash hands alone before meals while you sing.",
                Language.TELUGU to "ఇంట్లో: భోజనానికి ముందు పాట పాడుతూ పిల్లలను సొంతంగా చేతులు కడుక్కోనివ్వండి.",
                Language.HINDI to "घर पर: खाने से पहले गाना गाते हुए बच्चे को खुद हाथ धोने दें।")
        }.getValue(targetLanguage)
        return message to tip
    }
}
