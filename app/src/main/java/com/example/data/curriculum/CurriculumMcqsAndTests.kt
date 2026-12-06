package com.example.data.curriculum

import com.example.data.model.ClassLevel
import com.example.data.model.McqQuestion
import com.example.data.model.MonthlyTestTemplate

object CurriculumMcqsAndTests {

    val mcqBank: List<McqQuestion> = listOf(
        // Physics 9
        McqQuestion(
            id = "mcq_phy9_1",
            subjectId = "phy_9",
            chapterId = "phy_9_ch1",
            question = "Which of the following is NOT a base SI unit?",
            options = listOf("Kilogram", "Kelvin", "Newton", "Candela"),
            correctIndex = 2,
            explanation = "Newton is a derived unit of force (kg·m/s²), whereas kilogram, kelvin, and candela are base SI units."
        ),
        McqQuestion(
            id = "mcq_phy9_2",
            subjectId = "phy_9",
            chapterId = "phy_9_ch1",
            question = "The least count of a standard Vernier Callipers is:",
            options = listOf("0.001 cm", "0.01 cm", "0.1 cm", "1.0 cm"),
            correctIndex = 1,
            explanation = "1 mm / 10 Vernier divisions = 0.1 mm = 0.01 cm."
        ),
        McqQuestion(
            id = "mcq_phy9_3",
            subjectId = "phy_9",
            chapterId = "phy_9_ch2",
            question = "The area under a speed-time graph represents:",
            options = listOf("Acceleration", "Momentum", "Distance covered", "Force"),
            correctIndex = 2,
            explanation = "Area = speed × time, which equals total distance covered by the moving body."
        ),
        McqQuestion(
            id = "mcq_phy9_4",
            subjectId = "phy_9",
            chapterId = "phy_9_ch3",
            question = "Rate of change of linear momentum of a body is equal to:",
            options = listOf("Torque", "Impulse", "Applied Force", "Kinetic Energy"),
            correctIndex = 2,
            explanation = "By Newton's 2nd Law in momentum form, F = ΔP / t."
        ),
        McqQuestion(
            id = "mcq_phy9_5",
            subjectId = "phy_9",
            chapterId = "phy_9_ch6",
            question = "Work done by a centripetal force on a body moving in a circle is always:",
            options = listOf("Maximum", "Negative", "Zero", "Infinite"),
            correctIndex = 2,
            explanation = "Centripetal force is perpendicular (θ = 90°) to instantaneous displacement, so W = F·S·cos(90°) = 0."
        ),
        // Chemistry 9
        McqQuestion(
            id = "mcq_chem9_1",
            subjectId = "chem_9",
            chapterId = "chem_9_ch1",
            question = "How many molecules are present in 18 g of pure water (H₂O)?",
            options = listOf("3.01 × 10²³", "6.02 × 10²³", "12.04 × 10²³", "1.8 × 10²³"),
            correctIndex = 1,
            explanation = "Molar mass of H₂O is 18 g/mol, so 18 g = 1 mole = 6.02 × 10²³ molecules."
        ),
        McqQuestion(
            id = "mcq_chem9_2",
            subjectId = "chem_9",
            chapterId = "chem_9_ch2",
            question = "Maximum number of electrons that can be accommodated in the M-shell (n = 3) is:",
            options = listOf("2", "8", "18", "32"),
            correctIndex = 2,
            explanation = "By Bohr's 2n² rule, for n = 3: 2 × (3)² = 18 electrons."
        ),
        McqQuestion(
            id = "mcq_chem9_3",
            subjectId = "chem_9",
            chapterId = "chem_9_ch4",
            question = "Which compound contains a triple covalent bond?",
            options = listOf("CH₄", "C₂H₄", "N₂", "H₂O"),
            correctIndex = 2,
            explanation = "In nitrogen molecule (N≡N), two nitrogen atoms share three pairs of electrons."
        ),
        // Biology 9
        McqQuestion(
            id = "mcq_bio9_1",
            subjectId = "bio_9",
            chapterId = "bio_9_ch1",
            question = "The scientific name of the Mustard plant studied in STBB Biology is:",
            options = listOf("Rana tigrina", "Brassica campestris", "Homo sapiens", "Rosa indica"),
            correctIndex = 1,
            explanation = "Brassica campestris is the botanical name of mustard; Rana tigrina is the frog."
        ),
        McqQuestion(
            id = "mcq_bio9_2",
            subjectId = "bio_9",
            chapterId = "bio_9_ch4",
            question = "Which organelle is known as the powerhouse of the eukaryotic cell?",
            options = listOf("Ribosome", "Golgi body", "Mitochondrion", "Lysosome"),
            correctIndex = 2,
            explanation = "Mitochondria carry out aerobic cellular respiration to synthesize ATP energy."
        ),
        // CS 9
        McqQuestion(
            id = "mcq_cs9_1",
            subjectId = "cs_9",
            chapterId = "cs_9_ch1",
            question = "Which electronic component characterized Second Generation computers?",
            options = listOf("Vacuum Tubes", "Transistors", "Microprocessors", "AI Chips"),
            correctIndex = 1,
            explanation = "1st generation used vacuum tubes, 2nd used transistors, 3rd used ICs, and 4th used microprocessors."
        ),
        McqQuestion(
            id = "mcq_cs9_2",
            subjectId = "cs_9",
            chapterId = "cs_9_ch4",
            question = "A Walkie-Talkie operates in which data transmission mode?",
            options = listOf("Simplex", "Half-Duplex", "Full-Duplex", "Parallel"),
            correctIndex = 1,
            explanation = "Half-Duplex allows two-way communication, but only one party can transmit at a time."
        ),
        // Math 9
        McqQuestion(
            id = "mcq_math9_1",
            subjectId = "math_9",
            chapterId = "math_9_ch1",
            question = "The value of i²⁴ is equal to:",
            options = listOf("1", "−1", "i", "−i"),
            correctIndex = 0,
            explanation = "i²⁴ = (i⁴)⁶ = (1)⁶ = 1."
        ),
        McqQuestion(
            id = "mcq_math9_2",
            subjectId = "math_9",
            chapterId = "math_9_ch2",
            question = "If log₁₀(x) = 3, then the value of x is:",
            options = listOf("30", "100", "1000", "300"),
            correctIndex = 2,
            explanation = "In exponential form, x = 10³ = 1000."
        ),
        // English 9 & Islamiat 9
        McqQuestion(
            id = "mcq_eng9_1",
            subjectId = "eng_9",
            chapterId = "eng_9_ch1",
            question = "The Holy Prophet (PBUH) delivered the Last Sermon in:",
            options = listOf("8 A.H.", "9 A.H.", "10 A.H.", "11 A.H."),
            correctIndex = 2,
            explanation = "The Last Sermon was delivered on 9th Dhul-Hijjah, 10 A.H. (632 A.D.)."
        ),
        McqQuestion(
            id = "mcq_eng9_2",
            subjectId = "eng_9",
            chapterId = "eng_9_ch2",
            question = "Which musical instrument did Shah Abdul Latif Bhittai invent?",
            options = listOf("Sitar", "Tambooro", "Rabab", "Bansuri"),
            correctIndex = 1,
            explanation = "Shah Abdul Latif Bhittai invented the 5-stringed Tambooro."
        ),
        // Class 10
        McqQuestion(
            id = "mcq_phy10_1",
            subjectId = "phy_10",
            chapterId = "phy_10_ch10",
            question = "If the length of a simple pendulum is quadrupled (4L), its time period becomes:",
            options = listOf("Half", "Double", "Four times", "Unchanged"),
            correctIndex = 1,
            explanation = "Since T ∝ √l, multiplying length by 4 multiplies T by √4 = 2."
        ),
        McqQuestion(
            id = "mcq_phy10_2",
            subjectId = "phy_10",
            chapterId = "phy_10_ch14",
            question = "1 kilowatt-hour (kWh) of electrical energy equals:",
            options = listOf("3.6 × 10³ J", "3.6 × 10⁵ J", "3.6 × 10⁶ J", "1000 J"),
            correctIndex = 2,
            explanation = "1 kWh = 1000 W × 3600 s = 3.6 × 10⁶ Joules."
        ),
        McqQuestion(
            id = "mcq_chem10_1",
            subjectId = "chem_10",
            chapterId = "chem_10_ch10",
            question = "What is the pH of a 0.001 M HCl aqueous solution?",
            options = listOf("1", "2", "3", "11"),
            correctIndex = 2,
            explanation = "[H⁺] = 10⁻³ M ⇒ pH = −log(10⁻³) = 3."
        ),
        McqQuestion(
            id = "mcq_math10_1",
            subjectId = "math_10",
            chapterId = "math_10_ch17",
            question = "If b² − 4ac < 0, the roots of ax² + bx + c = 0 are:",
            options = listOf("Real and equal", "Rational", "Imaginary / Complex", "Zero"),
            correctIndex = 2,
            explanation = "A negative discriminant yields square root of a negative number, producing complex conjugate roots."
        ),
        McqQuestion(
            id = "mcq_pst10_1",
            subjectId = "pst_10",
            chapterId = "pst_10_ch1",
            question = "Which provincial assembly first passed a resolution supporting the demand for Pakistan in 1943?",
            options = listOf("Punjab Assembly", "Sindh Assembly", "Bengal Assembly", "NWFP Assembly"),
            correctIndex = 1,
            explanation = "Sindh Legislative Assembly passed the historic resolution in 1943 in favor of Pakistan."
        ),
        // Class 11
        McqQuestion(
            id = "mcq_phy11_1",
            subjectId = "phy_11",
            chapterId = "phy_11_ch3",
            question = "A projectile achieves maximum horizontal range when launched at an angle of:",
            options = listOf("30°", "45°", "60°", "90°"),
            correctIndex = 1,
            explanation = "R = v₀² sin(2θ) / g is maximum when sin(2θ) = 1, i.e. 2θ = 90° ⇒ θ = 45°."
        ),
        McqQuestion(
            id = "mcq_chem11_1",
            subjectId = "chem_11",
            chapterId = "chem_11_ch3",
            question = "According to MOT, the bond order of the O₂ molecule is:",
            options = listOf("1", "1.5", "2", "3"),
            correctIndex = 2,
            explanation = "For O₂, bonding electrons = 10, antibonding = 6 ⇒ (10 − 6)/2 = 2."
        ),
        McqQuestion(
            id = "mcq_bio11_1",
            subjectId = "bio_11",
            chapterId = "bio_11_ch2",
            question = "The Induced Fit Model of enzyme action was proposed by:",
            options = listOf("Emil Fischer", "Daniel Koshland", "Watson & Crick", "Robert Hooke"),
            correctIndex = 1,
            explanation = "Daniel Koshland proposed the Induced Fit Model in 1958, refining Fischer's Lock & Key model."
        ),
        McqQuestion(
            id = "mcq_math11_1",
            subjectId = "math_11",
            chapterId = "math_11_ch2",
            question = "A square matrix A has an inverse A⁻¹ if and only if:",
            options = listOf("|A| = 0", "|A| ≠ 0", "A is rectangular", "A = 0"),
            correctIndex = 1,
            explanation = "Only non-singular matrices (|A| ≠ 0) have a multiplicative inverse A⁻¹ = Adj(A)/|A|."
        ),
        // Class 12
        McqQuestion(
            id = "mcq_phy12_1",
            subjectId = "phy_12",
            chapterId = "phy_12_ch11",
            question = "For an ideal gas, the relation between molar specific heats Cp and Cv is:",
            options = listOf("Cp + Cv = R", "Cp − Cv = R", "Cp / Cv = R", "Cp · Cv = R"),
            correctIndex = 1,
            explanation = "From the First Law of Thermodynamics, Cp − Cv = R (universal gas constant)."
        ),
        McqQuestion(
            id = "mcq_chem12_1",
            subjectId = "chem_12",
            chapterId = "chem_12_ch7",
            question = "Nitration of benzene at 55°C in the presence of conc. H₂SO₄ gives:",
            options = listOf("Aniline", "Nitrobenzene", "Phenol", "Toluene"),
            correctIndex = 1,
            explanation = "NO₂⁺ electrophile substitutes a hydrogen atom on the benzene ring forming nitrobenzene."
        ),
        McqQuestion(
            id = "mcq_math12_1",
            subjectId = "math_12",
            chapterId = "math_12_ch3",
            question = "What is the derivative of ln(3x) with respect to x?",
            options = listOf("3 / x", "1 / (3x)", "1 / x", "3 ln(x)"),
            correctIndex = 2,
            explanation = "d/dx [ln(3x)] = (1 / 3x) · 3 = 1 / x."
        ),
        McqQuestion(
            id = "mcq_bio12_1",
            subjectId = "bio_12",
            chapterId = "bio_12_ch20",
            question = "Which enzyme joins Okazaki fragments on the lagging DNA strand?",
            options = listOf("Helicase", "Primase", "DNA Ligase", "RNA Polymerase"),
            correctIndex = 2,
            explanation = "DNA Ligase seals phosphodiester nicks between Okazaki fragments."
        )
    )

    fun mcqsFor(classLevel: ClassLevel, subjectId: String? = null): List<McqQuestion> {
        val classSubjectIds = CurriculumCatalog.allSubjects
            .filter { it.classLevel == classLevel }
            .map { it.id }
            .toSet()

        val matched = mcqBank.filter { q ->
            if (subjectId != null) q.subjectId == subjectId
            else q.subjectId in classSubjectIds
        }
        return if (matched.isNotEmpty()) matched else mcqBank.take(6)
    }

    val monthlyTests: List<MonthlyTestTemplate> = listOf(
        MonthlyTestTemplate("mt_9_phy", "November Test", "Physics Monthly Assessment", ClassLevel.CLASS_9, "phy_9", "Physics", 10, 15, "Ch 1–3: Measurement, Kinematics & Dynamics"),
        MonthlyTestTemplate("mt_9_chem", "November Test", "Chemistry Monthly Assessment", ClassLevel.CLASS_9, "chem_9", "Chemistry", 10, 15, "Ch 1–4: Fundamentals, Atomic Structure & Bonding"),
        MonthlyTestTemplate("mt_9_math", "December Mock", "Mathematics Monthly Assessment", ClassLevel.CLASS_9, "math_9", "Mathematics", 10, 15, "Ch 1–2: Complex Numbers & Logarithms"),
        MonthlyTestTemplate("mt_10_phy", "November Test", "Physics SSC-II Monthly Test", ClassLevel.CLASS_10, "phy_10", "Physics", 10, 15, "Ch 10–14: SHM, Waves & Current Electricity"),
        MonthlyTestTemplate("mt_10_math", "December Mock", "Mathematics SSC-II Monthly Test", ClassLevel.CLASS_10, "math_10", "Mathematics", 10, 15, "Ch 17 & 30: Quadratics & Trigonometry"),
        MonthlyTestTemplate("mt_11_phy", "November Test", "Physics HSC-I Monthly Test", ClassLevel.CLASS_11, "phy_11", "Physics", 10, 15, "Ch 2–3: Vectors & Projectile Motion"),
        MonthlyTestTemplate("mt_11_chem", "November Test", "Chemistry HSC-I Monthly Test", ClassLevel.CLASS_11, "chem_11", "Chemistry", 10, 15, "Ch 1 & 3: Stoichiometry & Chemical Bonding"),
        MonthlyTestTemplate("mt_12_phy", "December Mock", "Physics HSC-II Monthly Test", ClassLevel.CLASS_12, "phy_12", "Physics", 10, 15, "Ch 11 & 18: Thermodynamics & Modern Physics"),
        MonthlyTestTemplate("mt_12_math", "December Mock", "Calculus HSC-II Monthly Test", ClassLevel.CLASS_12, "math_12", "Mathematics", 10, 15, "Ch 3: Differentiation & Integration")
    )
}
