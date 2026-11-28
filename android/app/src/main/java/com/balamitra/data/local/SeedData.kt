package com.balamitra.data.local

import com.balamitra.core.model.ActivityOutcome
import com.balamitra.core.model.DevelopmentDomain
import com.balamitra.core.model.GrowthStatus
import com.balamitra.core.model.MaterialLocation

object SeedData {
    // Non-personal reference data only. Synthetic DEMO children are loaded from
    // assets/demo_children.json (data/generate_synthetic.py, seed 2026) when the
    // worker turns on Demo mode at login. See DemoSeed.kt.

    val activities = listOf(
        // Age 1 - 2 Years Activities
        ActivityEntity(
            id = "act_rattle_rhythm",
            title = "Rattle & Clap Rhythm",
            domain = DevelopmentDomain.MOTOR,
            minAgeYears = 1,
            maxAgeYears = 2,
            durationMinutes = 4,
            requiredMaterialsList = "Rattle or Bottle with dry lentils, Hands",
            stepsList = "Shake rattle gently to left and right|Observe if child tracks with head and eyes|Clap hands together and invite child to clap",
            whatToObserve = "Does the child turn their head to track the sound and attempt to clap with both palms?",
            parentExplanationEn = "Today we practiced hearing and clapping to sounds. At home, clap your hands while singing to encourage hand coordination.",
            parentExplanationHi = "आज हमने ताली बजाने और आवाज़ सुनने का अभ्यास किया। घर पर बच्चे के सामने ताली बजाकर गाने गाएं।",
            parentExplanationTe = "ఈరోజు శబ్దం వినడం, చప్పట్లు కొట్టడం ప్రాక్టీస్ చేశాము. ఇంట్లో కూడా పాటకు చప్పట్లు కొట్టించండి."
        ),
        ActivityEntity(
            id = "act_roll_soft_ball",
            title = "Gentle Rolling Ball",
            domain = DevelopmentDomain.MOTOR,
            minAgeYears = 1,
            maxAgeYears = 2,
            durationMinutes = 5,
            requiredMaterialsList = "Soft cloth ball or sponge ball",
            stepsList = "Sit on mat opposite to child|Roll ball gently toward child's hands|Encourage child to push or roll it back",
            whatToObserve = "Can the child stop the rolling ball with hands and push it back forward?",
            parentExplanationEn = "Rolling a ball develops balance and arm strength. Practice rolling small fruits or soft toys at home.",
            parentExplanationHi = "गेंद लुढ़काने से बच्चे का संतुलन और हाथों की ताकत बढ़ती है। घर पर भी हल्के खिलौने लुढ़काने का खेल खेलें।",
            parentExplanationTe = "బంతిని దొర్లించడం వల్ల బ్యాలెన్స్ మరియు చేతుల బలం పెరుగుతుంది. ఇంట్లో కూడా మెత్తటి వస్తువులతో ఈ ఆట ఆడించండి."
        ),

        // Age 2 - 3 Years Activities
        ActivityEntity(
            id = "act_object_sorting",
            title = "Big & Small Leaf Matching",
            domain = DevelopmentDomain.LANGUAGE_COGNITIVE,
            minAgeYears = 2,
            maxAgeYears = 4,
            durationMinutes = 5,
            requiredMaterialsList = "Leaves, Paper",
            stepsList = "Collect 3 large leaves and 3 small leaves|Draw two circles on paper (one big, one small)|Ask child to sort the leaves into their matching circle",
            whatToObserve = "Does the child differentiate relative size and sort independently?",
            parentExplanationEn = "Today we practiced sorting leaves by size. At home, ask the child to help separate big and small onions or spoons.",
            parentExplanationHi = "आज हमने बड़े और छोटे पत्तों को अलग करना सीखा। घर पर भी बच्चे से बड़े और छोटे चम्मच अलग करवाएं।",
            parentExplanationTe = "ఈరోజు పెద్ద మరియు చిన్న ఆకులను వేరు చేయడం ప్రాక్టీస్ చేశాము. ఇంట్లో పెద్ద ఉల్లిపాయలు, చిన్న ఉల్లిపాయలు వేరు చేయించండి."
        ),
        ActivityEntity(
            id = "act_animal_sounds",
            title = "Animal Sound Safari",
            domain = DevelopmentDomain.LANGUAGE_COGNITIVE,
            minAgeYears = 2,
            maxAgeYears = 3,
            durationMinutes = 5,
            requiredMaterialsList = "Animal picture cards or gestures",
            stepsList = "Make a cow sound ('Ambaa') and show action|Ask child: 'How does the puppy bark?'|Celebrate each sound the child repeats",
            whatToObserve = "Does the child mimic sounds and connect them with familiar animals?",
            parentExplanationEn = "Making animal sounds expands speech vocabulary and listening skills. Play this game during daily chores.",
            parentExplanationHi = "जानवरों की आवाज़ें निकालने से बच्चे की बोलने की क्षमता बढ़ती है। घर पर भी बिल्ली या गाय की आवाज़ का खेल खेलें।",
            parentExplanationTe = "జంతువుల శబ్దాలు పలకడం వల్ల పిల్లల భాషా పరిజ్ఞానం పెరుగుతుంది. ఇంట్లో ఆవు, పిల్లి శబ్దాలు పలికించండి."
        ),

        // Age 3 - 4 Years Activities
        ActivityEntity(
            id = "act_color_cups",
            title = "Colour Cup Challenge",
            domain = DevelopmentDomain.LANGUAGE_COGNITIVE,
            minAgeYears = 3,
            maxAgeYears = 5,
            durationMinutes = 5,
            requiredMaterialsList = "Cups, Bottle caps",
            stepsList = "Place a red cup and a blue cup on the mat|Ask child: 'Put two caps in the red cup, then bring the blue cup to me'|Smile and observe if both steps are done in order without repeating",
            whatToObserve = "Can the child hold two sequential instructions in memory and execute them with physical objects?",
            parentExplanationEn = "Today the child practiced following two actions in order. You can ask at home: 'Pick up your spoon and put it on the plate'.",
            parentExplanationHi = "आज बच्चे ने दो निर्देशों को क्रम से पूरा करना सीखा। घर पर कहें: 'चम्मच उठाओ और थाली में रखो'।",
            parentExplanationTe = "ఈరోజు రెండు పనులను క్రమంలో చేయడం నేర్చుకున్నారు. ఇంట్లో: 'స్పూన్ తీసి ప్లేటులో పెట్టు' అని చెప్పి చూడండి."
        ),
        ActivityEntity(
            id = "act_thread_beads",
            title = "Bottle Cap Threading",
            domain = DevelopmentDomain.MOTOR,
            minAgeYears = 3,
            maxAgeYears = 5,
            durationMinutes = 7,
            requiredMaterialsList = "Bottle caps with holes, Thread",
            stepsList = "Use caps with small holes or empty thread spools|Guide the child to thread string through 3 items|Praise steady finger control",
            whatToObserve = "Pincer grasp and hand-eye coordination stability.",
            parentExplanationEn = "Your child practiced threading thread through bottle caps. This builds finger strength for holding pencils later.",
            parentExplanationHi = "बच्चे ने धागे में ढक्कन पिरोने का अभ्यास किया। इससे भविष्य में पेंसिल पकड़ने के लिए उंगलियों में मजबूती आती है।",
            parentExplanationTe = "దారంలో మూతలు గుచ్చడం సాధన చేశారు. ఇది భవిష్యత్తులో పెన్సిల్ సరిగ్గా పట్టుకోవడానికి చేతి బలాన్ని ఇస్తుంది."
        ),

        // Age 4 - 5 Years Activities
        ActivityEntity(
            id = "act_sand_shapes",
            title = "Sand & Rangoli Shapes",
            domain = DevelopmentDomain.LANGUAGE_COGNITIVE,
            minAgeYears = 4,
            maxAgeYears = 5,
            durationMinutes = 6,
            requiredMaterialsList = "Clean sand or dry rice flour tray",
            stepsList = "Draw a circle in the sand with your index finger|Ask child to draw a circle next to it|Next draw a triangle or sun and ask child to copy",
            whatToObserve = "Can the child replicate geometric shapes with their index finger?",
            parentExplanationEn = "Drawing shapes in sand strengthens hand muscles and spatial reasoning before formal writing starts.",
            parentExplanationHi = "रेत या रंगोली में आकृतियां बनाना बच्चों को लिखना सीखने से पहले उंगलियों को मजबूत बनाता है।",
            parentExplanationTe = "ఇసుకలో లేదా పిండిలో ఆకారాలు గీయడం వల్ల రాయడానికి అవసరమైన వేళ్ల కండరాలు దృఢపడతాయి."
        ),
        ActivityEntity(
            id = "act_story_sequence",
            title = "Two-Picture Story Clues",
            domain = DevelopmentDomain.LANGUAGE_COGNITIVE,
            minAgeYears = 3,
            maxAgeYears = 5,
            durationMinutes = 5,
            requiredMaterialsList = "Paper, Chalk",
            stepsList = "Draw sun rising, then child brushing teeth on slate|Ask child: 'What do we do first? What do we do next?'|Encourage child to explain sequence in their words",
            whatToObserve = "Can the child verbalize what happens first and what happens next?",
            parentExplanationEn = "We talked about what we do first and next in the morning. Ask your child what happens after bath time.",
            parentExplanationHi = "हमने सुबह के कामों के क्रम पर बात की। घर पर भी बच्चे से पूछें कि नहाने के बाद क्या करते हैं।",
            parentExplanationTe = "ఉదయం మొదట ఏం చేస్తాం, తరువాత ఏం చేస్తాం అని అడిగాము. ఇంట్లో స్నానం తర్వాత ఏం చేస్తారో చెప్పించండి."
        ),

        // Age 5 - 6 Years Activities (School Readiness)
        ActivityEntity(
            id = "act_letter_tracing",
            title = "Slate Letter Tracing & Sounds",
            domain = DevelopmentDomain.LANGUAGE_COGNITIVE,
            minAgeYears = 5,
            maxAgeYears = 6,
            durationMinutes = 8,
            requiredMaterialsList = "Slate, Chalk",
            stepsList = "Write first letter of child's name in large font on slate|Say the sound clearly and guide child's finger over it|Ask child to trace with chalk 3 times",
            whatToObserve = "Can the child maintain correct finger posture and trace the curve without lifting chalk abruptly?",
            parentExplanationEn = "Tracing letters on slate prepares children for primary school writing and phonics.",
            parentExplanationHi = "स्लेट पर अक्षरों का अभ्यास बच्चे को पहली कक्षा में लिखने और पढ़ने के लिए तैयार करता है।",
            parentExplanationTe = "పలకపై అక్షరాల దిద్దుడు పిల్లలను 1వ తరగతి చదువుకు సిద్ధం చేస్తుంది."
        ),
        ActivityEntity(
            id = "act_rope_jump_count",
            title = "Rope Hop & Count Challenge",
            domain = DevelopmentDomain.MOTOR,
            minAgeYears = 5,
            maxAgeYears = 6,
            durationMinutes = 6,
            requiredMaterialsList = "Jumping rope or chalk line on ground",
            stepsList = "Place rope flat on ground|Ask child to jump forward and backward across rope|Count together: 1, 2, 3... up to 10 with each jump",
            whatToObserve = "Bilateral jumping coordination and synchronous verbal counting.",
            parentExplanationEn = "Hopping while counting builds core physical balance and early math numeracy skills.",
            parentExplanationHi = "कूदते हुए गिनती करना शारीरिक संतुलन और गणित की बुनियादी समझ को बढ़ाता है।",
            parentExplanationTe = "గెంతుతూ లెక్కించడం వల్ల శరీర సమతుల్యత మరియు ప్రాథమిక గణిత నైపుణ్యాలు అలవడతాయి."
        ),

        // Specialized Inclusive & Disability-Adaptive Activities
        ActivityEntity(
            id = "act_visual_gesture_cards",
            title = "Visual Flashcards & Gestural Naming",
            domain = DevelopmentDomain.LANGUAGE_COGNITIVE,
            minAgeYears = 3,
            maxAgeYears = 6,
            durationMinutes = 5,
            requiredMaterialsList = "Illustrated picture cards (water, food, ball), Hands",
            stepsList = "Hold card at eye level and sign the action|Point to card and voice sound slowly ('Mmm-milk')|Praise gesture or eye point without pressuring verbal output",
            whatToObserve = "Does the child initiate communication using eye contact, pointing, or gestural signing?",
            parentExplanationEn = "Visual card pairing bridges speech delay by connecting real objects with gestures before full verbal fluency.",
            parentExplanationHi = "चित्र कार्ड और इशारों का उपयोग बोलने में देरी वाले बच्चों को आत्मविश्वास से संवाद करना सिखाता है।",
            parentExplanationTe = "చిత్రపటాలు మరియు సంజ్ఞల ద్వారా మాట్లాడటం వల్ల మాటలు ఆలస్యమైన పిల్లలలో భావవ్యక్తీకరణ వేగంగా మెరుగుపడుతుంది."
        ),
        ActivityEntity(
            id = "act_seated_clay_press",
            title = "Seated Clay Press & Finger Rolling",
            domain = DevelopmentDomain.MOTOR,
            minAgeYears = 3,
            maxAgeYears = 6,
            durationMinutes = 6,
            requiredMaterialsList = "Soft natural clay or wheat dough (Atta), Mat",
            stepsList = "Seat child comfortably on supported mat|Place soft dough ball within arm's reach|Guide fingers to press, pinch, and roll small beads",
            whatToObserve = "Palmar grip pressure and sensory tolerance without requiring standing balance.",
            parentExplanationEn = "Seated dough pressing builds hand strength for children with mobility challenges without physical strain.",
            parentExplanationHi = "बैठकर आटे या मिट्टी को दबाने से बिना थके हाथों की पकड़ मजबूत होती है।",
            parentExplanationTe = "కూర్చుని మట్టి లేదా పిండిని ఒత్తడం వల్ల నడకలో సమస్య ఉన్న పిల్లలకు చేతుల నైపుణ్యం పెరుగుతుంది."
        ),
        ActivityEntity(
            id = "act_tactile_texture_mat",
            title = "Calming Tactile Texture Path",
            domain = DevelopmentDomain.SELF_CARE,
            minAgeYears = 3,
            maxAgeYears = 6,
            durationMinutes = 5,
            requiredMaterialsList = "Cloth pieces, dry pulses, smooth stones, quiet corner mat",
            stepsList = "Guide child to quiet corner with low lighting|Let child touch smooth velvet, rough jute, cool stones at own pace|Provide unhurried deep pressure touch",
            whatToObserve = "Reduction in sensory agitation and steady tactile exploration.",
            parentExplanationEn = "Texture mats help calm sensory-sensitive and neurodivergent children who feel overwhelmed by loud classroom noises.",
            parentExplanationHi = "अलग-अलग सतहों को छूने से संवेदी रूप से संवेदनशील बच्चे शांत और एकाग्र होते हैं।",
            parentExplanationTe = "వివిధ ఉపరితలాలను తాకడం వల్ల ఎక్కువ శబ్దాలకు ఆందోళన చెందే పిల్లలు ప్రశాంతంగా ఉంటారు."
        )
    )


    val activityAttempts = emptyList<ActivityAttemptEntity>()

    val materials = listOf(
        MaterialInventoryEntity("mat_cups", "Plastic / Paper Cups", MaterialLocation.BOTH, true),
        MaterialInventoryEntity("mat_spoons", "Spoons (Steel / Plastic)", MaterialLocation.BOTH, true),
        MaterialInventoryEntity("mat_caps", "Clean Bottle Caps", MaterialLocation.BOTH, true),
        MaterialInventoryEntity("mat_paper", "Scrap / Plain Paper", MaterialLocation.BOTH, true),
        MaterialInventoryEntity("mat_thread", "Thread / String", MaterialLocation.BOTH, true),
        MaterialInventoryEntity("mat_boxes", "Small Cardboard Boxes", MaterialLocation.BOTH, true),
        MaterialInventoryEntity("mat_chalk", "Chalk / Slate", MaterialLocation.ANGANWADI, true),
        MaterialInventoryEntity("mat_leaves", "Leaves / Twigs", MaterialLocation.BOTH, true),
        MaterialInventoryEntity("mat_pebbles", "Smooth Pebbles", MaterialLocation.BOTH, true),
        MaterialInventoryEntity("mat_rope", "Rope / Cord", MaterialLocation.ANGANWADI, true)
    )
}
