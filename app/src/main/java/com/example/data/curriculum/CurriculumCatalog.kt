package com.example.data.curriculum

import com.example.data.model.AcademicGroup
import com.example.data.model.BoardQuestion
import com.example.data.model.ChapterInfo
import com.example.data.model.ClassLevel
import com.example.data.model.SubjectInfo

object CurriculumCatalog {

    private fun ch(
        id: String,
        num: Int,
        title: String,
        summary: String,
        weightage: Int,
        concepts: List<String>,
        formulas: List<String>,
        shorts: List<BoardQuestion>,
        longs: List<String>,
        tip: String
    ) = ChapterInfo(
        id = id,
        number = num,
        title = title,
        summary = summary,
        boardWeightagePercent = weightage,
        keyConcepts = concepts,
        formulasAndLaws = formulas,
        shortQuestions = shorts,
        longQuestions = longs,
        examTip = tip
    )

    val allSubjects: List<SubjectInfo> by lazy {
        val base = listOf(
            // ==================== CLASS 9 (SSC PART I) ====================
            SubjectInfo(
                id = "phy_9",
                name = "Physics",
                classLevel = ClassLevel.CLASS_9,
                textbookCode = "STBB-PHY-09",
                totalMarks = 75,
                mcqMarks = 15,
                shortMarks = 30,
                longMarks = 30,
                description = "Physical quantities, kinematics, dynamics, turning effect of forces, gravitation, work & energy, properties of matter, and thermal properties.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.SCIENCE_BIO, AcademicGroup.SCIENCE_CS),
                chapters = listOf(
                    ch(
                        id = "phy_9_ch1",
                        num = 1,
                        title = "Physical Quantities & Measurement",
                        summary = "Covers base and derived SI units, scientific notation, vernier callipers, screw gauge, physical balance, and significant figures per STBB Class 9 Physics.",
                        weightage = 11,
                        concepts = listOf(
                            "7 Base Quantities: Length (m), Mass (kg), Time (s), Electric Current (A), Temperature (K), Intensity of Light (cd), Amount of Substance (mol).",
                            "Vernier Callipers measures length accurately up to 0.1 mm (Least Count = 0.01 cm).",
                            "Micrometer Screw Gauge measures thickness/diameter up to 0.01 mm (Least Count = Pitch / Divisions on circular scale).",
                            "Zero error can be positive or negative and must be corrected in final measurement."
                        ),
                        formulas = listOf(
                            "L.C. (Vernier) = Smallest division on main scale / Total divisions on Vernier scale",
                            "L.C. (Screw Gauge) = Pitch / No. of divisions on circular scale = 0.5 mm / 50 = 0.01 mm",
                            "Density (ρ) = Mass (m) / Volume (V)  [kg m⁻³]"
                        ),
                        shorts = listOf(
                            BoardQuestion("Define Least Count of Vernier Callipers.", "The minimum measurement that can be taken accurately with a Vernier Callipers is 0.1 mm or 0.01 cm."),
                            BoardQuestion("Differentiate between base and derived quantities.", "Base quantities (7) are independent physical quantities (e.g. mass, length, time), while derived quantities are expressed in terms of base quantities (e.g. speed, force).")
                        ),
                        longs = listOf(
                            "Explain construction, working, and zero-error correction of a Micrometer Screw Gauge.",
                            "State the rules for determining significant figures with suitable examples."
                        ),
                        tip = "In BISE Larkana Section B, always write SI units and formula before substituting numerical values."
                    ),
                    ch(
                        id = "phy_9_ch2",
                        num = 2,
                        title = "Kinematics",
                        summary = "Rest and motion, scalar vs vector quantities, speed, velocity, acceleration, distance-time graphs, and the three equations of uniformly accelerated motion.",
                        weightage = 14,
                        concepts = listOf(
                            "Distance is scalar (always positive); Displacement is the shortest directed distance between two points.",
                            "Slope of distance-time graph gives speed; slope of speed-time graph gives acceleration.",
                            "Area under speed-time graph equals total distance covered.",
                            "Free fall acceleration near Earth's surface is g = 9.8 m/s² (often taken as 10 m/s²)."
                        ),
                        formulas = listOf(
                            "vf = vi + a·t",
                            "S = vi·t + ½ a·t²",
                            "2·a·S = vf² − vi²"
                        ),
                        shorts = listOf(
                            BoardQuestion("What does the slope of a velocity-time graph represent?", "It represents the acceleration of the moving body."),
                            BoardQuestion("Can a body have zero velocity and non-zero acceleration?", "Yes, at the highest point of a projectile thrown vertically upward, velocity is zero while acceleration equals g downward.")
                        ),
                        longs = listOf(
                            "Derive the second and third equations of motion graphically using a speed-time graph.",
                            "Solve numerical problems involving uniformly accelerated motion and free fall."
                        ),
                        tip = "Graphical derivations of 2nd and 3rd equations of motion appear frequently in Section C (10 marks)."
                    ),
                    ch(
                        id = "phy_9_ch3",
                        num = 3,
                        title = "Dynamics",
                        summary = "Force, inertia, Newton's three laws of motion, linear momentum, conservation of momentum, friction, and centripetal force.",
                        weightage = 15,
                        concepts = listOf(
                            "Newton's 1st Law (Law of Inertia): A body continues its state of rest or uniform motion unless acted upon by an unbalanced external force.",
                            "Newton's 2nd Law: Net force produces acceleration directly proportional to force and inversely proportional to mass (F = ma).",
                            "Law of Conservation of Momentum: Total momentum of an isolated system remains constant before and after collision.",
                            "Centripetal force keeps an object moving along a circular path directed toward the center."
                        ),
                        formulas = listOf(
                            "F = m·a  [1 N = 1 kg·m/s²]",
                            "P = m·v  [N·s or kg·m/s]",
                            "F = ΔP / t",
                            "Fc = m·v² / r",
                            "fs = μs·R"
                        ),
                        shorts = listOf(
                            BoardQuestion("State the relation between force and rate of change of momentum.", "The rate of change of momentum of a body is equal to the applied net force: F = (mvf − mvi) / t."),
                            BoardQuestion("Why is banking of roads necessary on curved tracks?", "Banking provides a horizontal component of normal reaction to supply the needed centripetal force safely without skidding.")
                        ),
                        longs = listOf(
                            "State and prove the Law of Conservation of Linear Momentum for two colliding spheres.",
                            "Define friction, its types, advantages, disadvantages, and methods to reduce friction."
                        ),
                        tip = "Memorize exact statement and mathematical proof of F = ΔP/t and m₁u₁ + m₂u₂ = m₁v₁ + m₂v₂."
                    ),
                    ch(
                        id = "phy_9_ch6",
                        num = 6,
                        title = "Work, Energy & Power",
                        summary = "Mechanical work, kinetic and potential energy, interconversion of energy, efficiency, and power.",
                        weightage = 12,
                        concepts = listOf(
                            "Work is done when a force displaces a body in the direction of force: W = F·S·cosθ.",
                            "1 Joule is the work done when 1 N force moves a body 1 m along the force direction.",
                            "Kinetic Energy depends on mass and square of velocity; Potential Energy depends on mass, gravity, and height."
                        ),
                        formulas = listOf(
                            "W = F·S·cosθ  [Joule]",
                            "KE = ½ m·v²",
                            "PE = m·g·h",
                            "Power P = W / t  [Watt]"
                        ),
                        shorts = listOf(
                            BoardQuestion("When is work done by a force zero?", "When displacement is zero or the force is perpendicular (θ = 90°) to the displacement."),
                            BoardQuestion("Define 1 Watt.", "Power is 1 Watt if 1 Joule of work is done in 1 second.")
                        ),
                        longs = listOf(
                            "Derive expressions for Kinetic Energy and Gravitational Potential Energy.",
                            "Explain major renewable and non-renewable energy sources in Pakistan."
                        ),
                        tip = "Check cosθ angle carefully in Section A MCQs (e.g., centripetal force does zero work)."
                    )
                )
            ),
            SubjectInfo(
                id = "chem_9",
                name = "Chemistry",
                classLevel = ClassLevel.CLASS_9,
                textbookCode = "STBB-CHM-09",
                totalMarks = 75,
                mcqMarks = 15,
                shortMarks = 30,
                longMarks = 30,
                description = "Fundamentals of chemistry, atomic structure, periodic table & periodicity, chemical bonding, physical states of matter, solutions, and electrochemistry.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.SCIENCE_BIO, AcademicGroup.SCIENCE_CS),
                chapters = listOf(
                    ch(
                        id = "chem_9_ch1",
                        num = 1,
                        title = "Fundamentals of Chemistry",
                        summary = "Branches of chemistry, elements, compounds, mixtures, empirical and molecular formulas, mole concept, and Avogadro's number.",
                        weightage = 13,
                        concepts = listOf(
                            "1 mole of any substance contains 6.02 × 10²³ particles (Avogadro's Number, NA).",
                            "Empirical formula shows the simplest whole-number ratio of atoms; Molecular formula = n × (Empirical formula).",
                            "Compounds have fixed composition by mass; mixtures retain component properties."
                        ),
                        formulas = listOf(
                            "Number of moles (n) = Given mass (g) / Molar mass (g/mol)",
                            "Number of particles = n × 6.02 × 10²³",
                            "n = Molecular mass / Empirical formula mass"
                        ),
                        shorts = listOf(
                            BoardQuestion("Define Avogadro's Number.", "It is the number of atoms, ions, or molecules present in one mole of a substance, equal to 6.02 × 10²³."),
                            BoardQuestion("Give 3 differences between a compound and a mixture.", "Compounds have fixed ratio, chemical combination, and new properties; mixtures have variable ratio, physical mixing, and retain original properties.")
                        ),
                        longs = listOf(
                            "Calculate number of moles and molecules in given masses of CO₂, H₂O, and NaCl.",
                            "Explain different branches of chemistry with real-world applications."
                        ),
                        tip = "Practice mole-to-mass and mole-to-molecule numericals for guaranteed Section B marks."
                    ),
                    ch(
                        id = "chem_9_ch2",
                        num = 2,
                        title = "Atomic Structure",
                        summary = "Discovery of electron, proton, neutron, Rutherford's & Bohr's atomic models, electronic configuration, and isotopes.",
                        weightage = 14,
                        concepts = listOf(
                            "Cathode rays carry negative charge (electrons discovered by J.J. Thomson).",
                            "Bohr postulated fixed energy orbits (shells K, L, M, N) with max electrons 2n².",
                            "Isotopes have same atomic number (Z) but different mass number (A), e.g., Protium, Deuterium, Tritium."
                        ),
                        formulas = listOf(
                            "Max electrons in shell n = 2n²",
                            "Mass number A = Z (protons) + N (neutrons)"
                        ),
                        shorts = listOf(
                            BoardQuestion("Write two defects of Rutherford's atomic model.", "1. Accelerating electrons should continuously radiate energy and collapse into the nucleus. 2. It predicted a continuous spectrum instead of a line spectrum."),
                            BoardQuestion("List uses of Cobalt-60 and Carbon-14.", "Cobalt-60 is used in cancer radiotherapy; Carbon-14 is used in radiocarbon dating of fossils.")
                        ),
                        longs = listOf(
                            "Describe Bohr's atomic model postulates and how it resolved Rutherford's defects.",
                            "Explain isotopes of Hydrogen, Carbon, and Uranium with uses."
                        ),
                        tip = "Draw neat labeled shell diagrams for Na (11), Cl (17), and Mg (12) in board answers."
                    ),
                    ch(
                        id = "chem_9_ch4",
                        num = 4,
                        title = "Chemical Bonding",
                        summary = "Octet and duplet rules, ionic, covalent, coordinate covalent, and metallic bonds, plus intermolecular forces.",
                        weightage = 14,
                        concepts = listOf(
                            "Ionic bond forms by complete transfer of electrons from electropositive metal to electronegative non-metal (e.g., NaCl).",
                            "Covalent bond forms by mutual sharing of electron pairs (single, double, triple).",
                            "Hydrogen bonding gives water its unusually high boiling point."
                        ),
                        formulas = listOf(
                            "Na → Na⁺ + e⁻ ; Cl + e⁻ → Cl⁻ ; Na⁺ + Cl⁻ → NaCl"
                        ),
                        shorts = listOf(
                            BoardQuestion("Why do ionic compounds conduct electricity only in molten or aqueous state?", "In solid crystal lattice ions are fixed; when melted or dissolved in water, ions become free to move and carry charge."),
                            BoardQuestion("Define Coordinate Covalent Bond with an example.", "A bond where the shared electron pair is donated by only one atom, e.g., NH₄⁺ or H₃O⁺.")
                        ),
                        longs = listOf(
                            "Explain formation of Ionic and Covalent bonds with dot-and-cross diagrams.",
                            "Compare properties of ionic and covalent compounds."
                        ),
                        tip = "Dot-and-cross diagrams for CH₄, NH₃, H₂O, and NaCl earn full credit in Section C."
                    )
                )
            ),
            SubjectInfo(
                id = "bio_9",
                name = "Biology",
                classLevel = ClassLevel.CLASS_9,
                textbookCode = "STBB-BIO-09",
                totalMarks = 75,
                mcqMarks = 15,
                shortMarks = 30,
                longMarks = 30,
                description = "Introduction to biology, solving biological problems, biodiversity, cells & tissues, cell cycle, enzymes, bioenergetics, nutrition, and transport.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.SCIENCE_BIO),
                chapters = listOf(
                    ch(
                        id = "bio_9_ch1",
                        num = 1,
                        title = "Introduction to Biology",
                        summary = "Divisions and branches of biology, Quranic verses on origin of life, levels of biological organization, and careers.",
                        weightage = 10,
                        concepts = listOf(
                            "Three major divisions: Botany (plants), Zoology (animals), Microbiology (microorganisms).",
                            "Levels of organization: Sub-atomic → Atomic → Molecular → Organelle → Cell → Tissue → Organ → Organ system → Organism.",
                            "Jabir Bin Hayyan, Abdul Malik Asmai, and Bu Ali Sina are prominent Muslim scientists."
                        ),
                        formulas = listOf(
                            "Unicellular (Amoeba) vs Colonial (Volvox) vs Multicellular (Brassica campestris)"
                        ),
                        shorts = listOf(
                            BoardQuestion("Differentiate between Morphology and Anatomy.", "Morphology deals with external form and structure, whereas Anatomy studies internal organs and structures."),
                            BoardQuestion("Name the botanical name of Mustard plant and scientific name of Frog.", "Mustard: Brassica campestris; Frog: Rana tigrina.")
                        ),
                        longs = listOf(
                            "Describe the levels of biological organization from atom to biosphere.",
                            "Discuss contributions of Muslim scientists to Biology."
                        ),
                        tip = "Always underline scientific names (e.g., Rana tigrina) and capitalize only the genus name."
                    ),
                    ch(
                        id = "bio_9_ch4",
                        num = 4,
                        title = "Cells & Tissues",
                        summary = "Light vs electron microscopy, cell theory, prokaryotic vs eukaryotic cells, organelles, diffusion, osmosis, and plant/animal tissues.",
                        weightage = 16,
                        concepts = listOf(
                            "Cell Theory (Schleiden, Schwann, Virchow): All living organisms are made of cells; new cells arise from pre-existing cells.",
                            "Mitochondria are powerhouses producing ATP; Ribosomes synthesize proteins.",
                            "Xylem conducts water and minerals upward; Phloem translocates food."
                        ),
                        formulas = listOf(
                            "Magnification = Objective lens power × Eyepiece lens power"
                        ),
                        shorts = listOf(
                            BoardQuestion("Differentiate between Prokaryotic and Eukaryotic cells.", "Prokaryotic cells lack a true membrane-bound nucleus and membrane-bound organelles (e.g. bacteria), while Eukaryotic cells possess both."),
                            BoardQuestion("What is Plasmolysis?", "Shrinkage of cytoplasm away from the cell wall when a plant cell is placed in a hypertonic solution due to exosmosis.")
                        ),
                        longs = listOf(
                            "Draw and describe the ultra-structure of Mitochondria and Chloroplast.",
                            "Explain plant tissues: Meristematic and Permanent (Simple and Complex) tissues."
                        ),
                        tip = "Practice neat labeled diagrams of Animal Cell, Plant Cell, and Mitochondrion."
                    )
                )
            ),
            SubjectInfo(
                id = "cs_9",
                name = "Computer Science",
                classLevel = ClassLevel.CLASS_9,
                textbookCode = "STBB-CS-09",
                totalMarks = 75,
                mcqMarks = 15,
                shortMarks = 30,
                longMarks = 30,
                description = "Fundamentals of computer, operating systems, office automation, data communication, computer networks, computer security, and web development (HTML).",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.SCIENCE_CS),
                chapters = listOf(
                    ch(
                        id = "cs_9_ch1",
                        num = 1,
                        title = "Fundamentals of Computer",
                        summary = "Evolution and generations of computers, classification, CPU components (ALU, CU, Registers), memory hierarchy, and input/output devices.",
                        weightage = 15,
                        concepts = listOf(
                            "1st Gen: Vacuum Tubes; 2nd Gen: Transistors; 3rd Gen: ICs; 4th Gen: Microprocessors; 5th Gen: AI.",
                            "CPU consists of ALU (arithmetic/logic), CU (control/timing), and high-speed Registers.",
                            "RAM is volatile primary memory; ROM is non-volatile firmware storage."
                        ),
                        formulas = listOf(
                            "1 Byte = 8 Bits | 1 KB = 1024 Bytes | 1 MB = 1024 KB"
                        ),
                        shorts = listOf(
                            BoardQuestion("Differentiate between System Software and Application Software.", "System software manages hardware and provides a platform (e.g. Windows, Linux), while application software performs specific user tasks (e.g. MS Word)."),
                            BoardQuestion("Define Bus and its three types.", "A bus is a set of parallel wires transferring data inside a computer: Data Bus, Address Bus, and Control Bus.")
                        ),
                        longs = listOf(
                            "Explain the five generations of computers with technologies and examples.",
                            "Describe CPU architecture and main types of primary and secondary memory."
                        ),
                        tip = "Draw a neat block diagram of Computer System (Input → CPU [CU+ALU] + Memory → Output)."
                    ),
                    ch(
                        id = "cs_9_ch4",
                        num = 4,
                        title = "Data Communication & Networks",
                        summary = "Components of data communication, transmission modes, guided/unguided media, LAN/MAN/WAN, and network topologies.",
                        weightage = 16,
                        concepts = listOf(
                            "5 Components: Message, Sender, Receiver, Transmission Medium, Protocol.",
                            "Simplex (TV), Half-Duplex (Walkie-Talkie), Full-Duplex (Telephone).",
                            "Topologies: Bus, Star, Ring, Mesh."
                        ),
                        formulas = listOf(
                            "Transmission Modes: Simplex | Half-Duplex | Full-Duplex"
                        ),
                        shorts = listOf(
                            BoardQuestion("Why is Star topology widely used?", "Because failure of one cable or node does not bring down the entire network, and troubleshooting is easy via the central hub/switch."),
                            BoardQuestion("Compare Twisted Pair and Fiber Optic cable.", "Twisted pair uses copper electrical signals (lower cost, susceptible to EMI); Fiber optic uses light pulses (ultra-fast, immune to EMI).")
                        ),
                        longs = listOf(
                            "Explain Star, Bus, Ring, and Mesh topologies with diagrams, merits, and demerits.",
                            "Compare LAN, MAN, and WAN with practical examples."
                        ),
                        tip = "Include small topology diagrams in Section C for maximum marks."
                    )
                )
            ),
            SubjectInfo(
                id = "math_9",
                name = "Mathematics",
                classLevel = ClassLevel.CLASS_9,
                textbookCode = "STBB-MTH-09",
                totalMarks = 75,
                mcqMarks = 15,
                shortMarks = 30,
                longMarks = 30,
                description = "Real & complex numbers, logarithms, algebraic expressions, factorization, linear equations, coordinate geometry, and congruent triangle theorems.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.SCIENCE_BIO, AcademicGroup.SCIENCE_CS),
                chapters = listOf(
                    ch(
                        id = "math_9_ch1",
                        num = 1,
                        title = "Real & Complex Numbers",
                        summary = "Rational and irrational numbers, properties of real numbers, laws of exponents, and operations on complex numbers z = a + bi.",
                        weightage = 12,
                        concepts = listOf(
                            "Imaginary unit i = √(−1), so i² = −1.",
                            "Conjugate of z = a + bi is z̄ = a − bi.",
                            "Closure, Associative, Commutative, Identity, Inverse, and Distributive laws."
                        ),
                        formulas = listOf(
                            "i² = −1, i³ = −i, i⁴ = 1",
                            "(a + bi)(a − bi) = a² + b²",
                            "aᵐ · aⁿ = aᵐ⁺ⁿ ; (aᵐ)ⁿ = aᵐⁿ"
                        ),
                        shorts = listOf(
                            BoardQuestion("Simplify i²⁷ + i¹⁶.", "i²⁷ = (i⁴)⁶ · i³ = −i ; i¹⁶ = (i⁴)⁴ = 1. Answer = 1 − i."),
                            BoardQuestion("Find the multiplicative inverse of 3 − 4i.", "1/(3−4i) = (3+4i)/(9+16) = 3/25 + (4/25)i.")
                        ),
                        longs = listOf(
                            "Prove laws of exponents and simplify radical expressions.",
                            "Solve systems of equations involving complex numbers."
                        ),
                        tip = "Show every intermediate algebraic step cleanly; BISE examiners award step-marking."
                    ),
                    ch(
                        id = "math_9_ch2",
                        num = 2,
                        title = "Logarithms",
                        summary = "Scientific notation, common & natural logarithms, characteristic and mantissa, laws of logarithms, and numerical evaluation.",
                        weightage = 12,
                        concepts = listOf(
                            "aˣ = y ⟺ logₐ(y) = x (for a > 0, a ≠ 1).",
                            "Common log has base 10; Characteristic is the integer part, Mantissa is always positive decimal part."
                        ),
                        formulas = listOf(
                            "logₐ(m·n) = logₐ(m) + logₐ(n)",
                            "logₐ(m/n) = logₐ(m) − logₐ(n)",
                            "logₐ(mⁿ) = n·logₐ(m)",
                            "logₐ(b) = logc(b) / logc(a)"
                        ),
                        shorts = listOf(
                            BoardQuestion("Find characteristic of log(0.00452).", "Moving decimal 3 places right gives 4.52 × 10⁻³, so characteristic = −3 (3̄)."),
                            BoardQuestion("Evaluate log₂(32).", "32 = 2⁵, therefore log₂(32) = 5.")
                        ),
                        longs = listOf(
                            "Prove the four laws of logarithms.",
                            "Use logarithm tables to evaluate products, quotients, and roots."
                        ),
                        tip = "A logarithm numerical question appears in Section C nearly every BISE Larkana exam."
                    )
                )
            ),
            SubjectInfo(
                id = "eng_9",
                name = "English",
                classLevel = ClassLevel.CLASS_9,
                textbookCode = "STBB-ENG-09",
                totalMarks = 75,
                mcqMarks = 15,
                shortMarks = 30,
                longMarks = 30,
                description = "STBB prose & poetry lessons, comprehension, grammar (tenses, active/passive, direct/indirect), essay, letter & application writing.",
                isCompulsory = true,
                applicableGroups = setOf(AcademicGroup.SCIENCE_BIO, AcademicGroup.SCIENCE_CS, AcademicGroup.GENERAL_ARTS),
                chapters = listOf(
                    ch(
                        id = "eng_9_ch1",
                        num = 1,
                        title = "The Last Sermon of the Holy Prophet (PBUH)",
                        summary = "Historical context of Khutbah Hajjat-ul-Wida at Arafat (9th Dhul-Hijjah, 10 A.H.) emphasizing equality, justice, and brotherhood.",
                        weightage = 15,
                        concepts = listOf(
                            "Delivered in the Uranah valley of Mount Arafat in 632 A.D. (10 A.H.).",
                            "Proclaimed universal human equality: 'No Arab has superiority over a non-Arab except by piety (Taqwa).'",
                            "Protected rights of women, orphans, and eliminated blood feuds and usury."
                        ),
                        formulas = listOf(
                            "Grammar Focus: Active vs Passive Voice & Past Indefinite Tense"
                        ),
                        shorts = listOf(
                            BoardQuestion("When and where did the Holy Prophet (PBUH) deliver His Last Sermon?", "On 9th Dhul-Hijjah, 10 A.H. (632 A.D.) in the Uranah valley of Mount Arafat."),
                            BoardQuestion("What is the criterion of superiority in Islam according to the sermon?", "Piety and righteousness (Taqwa), not race, colour, or wealth.")
                        ),
                        longs = listOf(
                            "Write a summary of the key human rights principles announced in the Last Sermon.",
                            "Write an essay on 'Blessings of Science' or 'My Aim in Life'."
                        ),
                        tip = "Quote exact key phrases from the STBB lesson in short answers for full 3/3 marks."
                    ),
                    ch(
                        id = "eng_9_ch2",
                        num = 2,
                        title = "Shah Abdul Latif Bhittai",
                        summary = "Life, poetry (Shah Jo Risalo), spiritual message of love and peace, and cultural heritage of Bhit Shah, Sindh.",
                        weightage = 14,
                        concepts = listOf(
                            "Born in 1689 A.D. at Hala Haveli; settled on a sand mound (Bhit) in 1742.",
                            "Invented the 5-stringed musical instrument 'Tambooro'.",
                            "Shah Jo Risalo was compiled by his devotees in poetic chapters called 'Surs'."
                        ),
                        formulas = listOf(
                            "Grammar Focus: Direct & Indirect Narration + Prepositions"
                        ),
                        shorts = listOf(
                            BoardQuestion("Why is Shah Abdul Latif called Bhittai?", "Because he spent the later part of his life on a sand mound called 'Bhit' in Sindhi."),
                            BoardQuestion("What is the central message of Shah Jo Risalo?", "Universal love, peace, tolerance, and service to humanity.")
                        ),
                        longs = listOf(
                            "Write a detailed note on the life and poetry of Shah Abdul Latif Bhittai.",
                            "Translate given English paragraphs into Urdu or Sindhi."
                        ),
                        tip = "Remember exact dates (1689 birth, 1752 Urs/passing) for Section A MCQs."
                    )
                )
            ),
            SubjectInfo(
                id = "urd_9",
                name = "Urdu / Sindhi",
                classLevel = ClassLevel.CLASS_9,
                textbookCode = "STBB-URD-09",
                totalMarks = 75,
                mcqMarks = 15,
                shortMarks = 30,
                longMarks = 30,
                description = "STBB Urdu & Sindhi prose, nazm, ghazal tashreeh, khulasa, markazi khayal, letters, applications, and grammar.",
                isCompulsory = true,
                applicableGroups = setOf(AcademicGroup.SCIENCE_BIO, AcademicGroup.SCIENCE_CS, AcademicGroup.GENERAL_ARTS),
                chapters = listOf(
                    ch(
                        id = "urd_9_ch1",
                        num = 1,
                        title = "Hamd, Naat & Prose Summaries (Khulasa)",
                        summary = "Understanding poetic couplets (Ash'ar), poet biographies, Tashreeh format, and prose lesson summaries per BISE Larkana rubric.",
                        weightage = 20,
                        concepts = listOf(
                            "Tashreeh format: Hawala-e-Matn (Poem title & Poet name) → Mafhoom → Detailed Tashreeh.",
                            "Khulasa must be roughly one-third of the lesson covering all key plot points.",
                            "Distinguish Hamd (praise of Allah) and Naat (praise of Prophet Muhammad PBUH)."
                        ),
                        formulas = listOf(
                            "Format: عنوان + شاعر/مصنف کا نام + مرکزی خیال + تشریح"
                        ),
                        shorts = listOf(
                            BoardQuestion("What is the difference between Hamd and Naat?", "Hamd is a poem in praise of Allah Almighty, while Naat is in praise of Prophet Muhammad (PBUH)."),
                            BoardQuestion("What is Markazi Khayal?", "The central theme or core message of a poem expressed concisely in 4–6 lines.")
                        ),
                        longs = listOf(
                            "Write Tashreeh of selected couplets from Hamd and Naat with poet reference.",
                            "Write an application to the Principal for fee concession or character certificate."
                        ),
                        tip = "Always write Hawala-e-Nazm and Poet Name at the top of Tashreeh — it carries 2 dedicated marks."
                    )
                )
            ),
            SubjectInfo(
                id = "isl_9",
                name = "Islamiat",
                classLevel = ClassLevel.CLASS_9,
                textbookCode = "STBB-ISL-09",
                totalMarks = 50,
                mcqMarks = 10,
                shortMarks = 20,
                longMarks = 20,
                description = "Selected Quranic Ayat, Hadith Nabawi (PBUH), Seerat-e-Tayyiba, Islamic beliefs, and moral teachings.",
                isCompulsory = true,
                applicableGroups = setOf(AcademicGroup.SCIENCE_BIO, AcademicGroup.SCIENCE_CS, AcademicGroup.GENERAL_ARTS),
                chapters = listOf(
                    ch(
                        id = "isl_9_ch1",
                        num = 1,
                        title = "Al-Quran, Hadith & Seerat-e-Tayyiba",
                        summary = "Surah Al-Anfal selected verses, 10 Ahadith, patience, gratitude, honesty, and respect for parents and teachers.",
                        weightage = 35,
                        concepts = listOf(
                            "Surah Al-Anfal emphasizes obedience to Allah and His Messenger, unity, and steadfastness.",
                            "Hadith on seeking knowledge: 'Seeking knowledge is obligatory upon every Muslim.'",
                            "Honesty (Sidq) and Trustworthiness (Amanat) are pillars of Muslim character."
                        ),
                        formulas = listOf(
                            "Section A: 10 MCQs | Section B: 5 Short Qs (20 marks) | Section C: 2 Long Qs (20 marks)"
                        ),
                        shorts = listOf(
                            BoardQuestion("Translate: 'Seek knowledge from the cradle to the grave' / Hadith on knowledge.", "Seeking knowledge is an obligation upon every Muslim man and woman."),
                            BoardQuestion("List 3 qualities of true believers (Momineen) mentioned in Surah Al-Anfal.", "1. Hearts tremble at Allah's remembrance, 2. Faith increases when His verses are recited, 3. They put full trust in Allah.")
                        ),
                        longs = listOf(
                            "Translate and explain selected verses from Surah Al-Anfal.",
                            "Write a detailed note on Respect for Parents and Teachers in Islam."
                        ),
                        tip = "Include Quranic/Hadith translations in neat quotation marks to stand out."
                    )
                )
            ),

            // ==================== CLASS 10 (SSC PART II) ====================
            SubjectInfo(
                id = "phy_10",
                name = "Physics",
                classLevel = ClassLevel.CLASS_10,
                textbookCode = "STBB-PHY-10",
                totalMarks = 75,
                mcqMarks = 15,
                shortMarks = 30,
                longMarks = 30,
                description = "Simple harmonic motion & waves, sound, geometrical optics, electrostatics, current electricity, electromagnetism, electronics, and nuclear physics.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.SCIENCE_BIO, AcademicGroup.SCIENCE_CS),
                chapters = listOf(
                    ch(
                        id = "phy_10_ch10",
                        num = 10,
                        title = "Simple Harmonic Motion & Waves",
                        summary = "Restoring force, mass-spring system, simple pendulum, damped oscillations, wave types, and ripple tank phenomena.",
                        weightage = 14,
                        concepts = listOf(
                            "SHM occurs when acceleration is directly proportional to displacement and directed toward mean position (a ∝ −x).",
                            "Time period of a simple pendulum depends only on length (l) and gravity (g), independent of mass.",
                            "Transverse waves oscillate perpendicular to propagation; Longitudinal waves oscillate parallel."
                        ),
                        formulas = listOf(
                            "T = 2π √(l / g)  [Simple Pendulum]",
                            "T = 2π √(m / k)  [Mass-Spring System]",
                            "v = f·λ  [Wave Equation]",
                            "f = 1 / T"
                        ),
                        shorts = listOf(
                            BoardQuestion("Why does the time period of a simple pendulum not depend on the mass of the bob?", "In T = 2π√(l/g), mass cancels out because both gravitational pull and inertia are proportional to mass."),
                            BoardQuestion("Define Refraction and Diffraction of waves.", "Refraction is bending of waves when entering a different medium; Diffraction is bending of waves around sharp edges or slits.")
                        ),
                        longs = listOf(
                            "Prove that the motion of a simple pendulum is Simple Harmonic Motion and derive T = 2π√(l/g).",
                            "Explain the Ripple Tank experiment demonstrating reflection, refraction, and diffraction."
                        ),
                        tip = "Numerical problems using T = 2π√(l/g) and v = fλ are top favorites in BISE Larkana Class 10."
                    ),
                    ch(
                        id = "phy_10_ch14",
                        num = 14,
                        title = "Current Electricity",
                        summary = "Electric current, Ohm's law, resistance, series & parallel resistor combinations, Joule's law, electrical power, and safety.",
                        weightage = 16,
                        concepts = listOf(
                            "Ohm's Law: Current through a conductor is directly proportional to potential difference at constant temperature (V = IR).",
                            "In series: same current, Req = R₁ + R₂ + R₃. In parallel: same voltage, 1/Req = 1/R₁ + 1/R₂ + 1/R₃.",
                            "1 kWh = 3.6 × 10⁶ Joules (1 electrical unit)."
                        ),
                        formulas = listOf(
                            "I = Q / t  [Ampere]",
                            "V = I·R  [Ohm]",
                            "P = V·I = I²R = V²/R  [Watt]",
                            "H = I²·R·t  [Joule's Law]"
                        ),
                        shorts = listOf(
                            BoardQuestion("Differentiate between Ohmic and Non-Ohmic conductors.", "Ohmic conductors obey V = IR giving a straight-line I-V graph (e.g. copper); Non-Ohmic conductors have non-linear graphs (e.g. filament bulb, diode)."),
                            BoardQuestion("Why are household appliances connected in parallel?", "So every appliance receives full mains voltage (220V) and can be switched on/off independently.")
                        ),
                        longs = listOf(
                            "Derive equivalent resistance formulas for resistors connected in series and parallel.",
                            "State and derive Joule's Law of heating and solve numericals on kWh electricity billing."
                        ),
                        tip = "Always draw the circuit diagram neatly when deriving series/parallel resistor formulas."
                    )
                )
            ),
            SubjectInfo(
                id = "chem_10",
                name = "Chemistry",
                classLevel = ClassLevel.CLASS_10,
                textbookCode = "STBB-CHM-10",
                totalMarks = 75,
                mcqMarks = 15,
                shortMarks = 30,
                longMarks = 30,
                description = "Chemical equilibrium, acids/bases/salts, organic chemistry, hydrocarbons, biochemistry, environmental chemistry, and chemical industries.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.SCIENCE_BIO, AcademicGroup.SCIENCE_CS),
                chapters = listOf(
                    ch(
                        id = "chem_10_ch9",
                        num = 9,
                        title = "Chemical Equilibrium",
                        summary = "Reversible vs irreversible reactions, dynamic equilibrium, Law of Mass Action, Kc expression, and Le Chatelier's principle.",
                        weightage = 15,
                        concepts = listOf(
                            "At dynamic equilibrium, forward reaction rate equals reverse reaction rate and concentrations remain constant.",
                            "Equilibrium constant Kc = [Products] / [Reactants] (coefficients become exponents).",
                            "Large Kc means reaction proceeds nearly to completion; small Kc means reactants predominate."
                        ),
                        formulas = listOf(
                            "aA + bB ⇌ cC + dD  ⇒  Kc = [C]ᶜ[D]ᵈ / [A]ᵃ[B]ᵇ"
                        ),
                        shorts = listOf(
                            BoardQuestion("Write two macroscopic characteristics of dynamic equilibrium.", "1. Reaction appears stopped but continues in both directions at equal rates. 2. Achievable only in a closed system."),
                            BoardQuestion("Write Kc expression for N₂ + 3H₂ ⇌ 2NH₃.", "Kc = [NH₃]² / ([N₂][H₂]³).")
                        ),
                        longs = listOf(
                            "State and derive the Law of Mass Action for a general reversible reaction.",
                            "Explain the importance of Kc in predicting direction and extent of a reaction."
                        ),
                        tip = "Master writing Kc units carefully — sometimes moles/dm³ cancel out completely!"
                    ),
                    ch(
                        id = "chem_10_ch10",
                        num = 10,
                        title = "Acids, Bases & Salts",
                        summary = "Arrhenius, Bronsted-Lowry & Lewis concepts, pH scale, indicators, neutralization, and types/uses of salts.",
                        weightage = 15,
                        concepts = listOf(
                            "Arrhenius: Acids give H⁺ in water; Bases give OH⁻.",
                            "Bronsted-Lowry: Acid is proton donor; Base is proton acceptor.",
                            "pH = −log[H⁺]; pH < 7 acidic, pH = 7 neutral, pH > 7 basic; pH + pOH = 14."
                        ),
                        formulas = listOf(
                            "pH = −log[H⁺]  ;  pOH = −log[OH⁻]",
                            "pH + pOH = 14  (at 25°C)",
                            "HCl + NaOH → NaCl + H₂O"
                        ),
                        shorts = listOf(
                            BoardQuestion("What is a Lewis Acid and Lewis Base?", "Lewis Acid is an electron-pair acceptor (e.g. BF₃, AlCl₃); Lewis Base is an electron-pair donor (e.g. NH₃, H₂O)."),
                            BoardQuestion("Calculate pH of 0.01 M HCl solution.", "[H⁺] = 10⁻² M, so pH = −log(10⁻²) = 2.")
                        ),
                        longs = listOf(
                            "Compare Arrhenius, Bronsted-Lowry, and Lewis theories of acids and bases with examples.",
                            "Define salts and explain normal, acidic, basic, double, and complex salts."
                        ),
                        tip = "pH calculation numericals are almost guaranteed in Class 10 Section B."
                    )
                )
            ),
            SubjectInfo(
                id = "math_10",
                name = "Mathematics",
                classLevel = ClassLevel.CLASS_10,
                textbookCode = "STBB-MTH-10",
                totalMarks = 75,
                mcqMarks = 15,
                shortMarks = 30,
                longMarks = 30,
                description = "Quadratic equations, theory of quadratic equations, variations, partial fractions, sets & functions, trigonometry, and circle theorems.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.SCIENCE_BIO, AcademicGroup.SCIENCE_CS),
                chapters = listOf(
                    ch(
                        id = "math_10_ch17",
                        num = 17,
                        title = "Quadratic Equations",
                        summary = "Standard quadratic form ax² + bx + c = 0, factorization, completing square, quadratic formula, and radical equations.",
                        weightage = 15,
                        concepts = listOf(
                            "Discriminant Δ = b² − 4ac determines the nature of roots.",
                            "If Δ > 0: roots are real & unequal; Δ = 0: real & equal; Δ < 0: imaginary/complex.",
                            "Sum of roots α + β = −b/a; Product of roots α·β = c/a."
                        ),
                        formulas = listOf(
                            "x = (−b ± √(b² − 4ac)) / 2a",
                            "α + β = −b/a  ;  α·β = c/a",
                            "x² − S·x + P = 0"
                        ),
                        shorts = listOf(
                            BoardQuestion("Find the nature of roots of x² − 5x + 6 = 0.", "Δ = (−5)² − 4(1)(6) = 25 − 24 = 1 > 0 (perfect square), so roots are rational, real, and unequal."),
                            BoardQuestion("Form a quadratic equation whose roots are 3 and −4.", "S = 3 + (−4) = −1, P = −12 ⇒ x² + x − 12 = 0.")
                        ),
                        longs = listOf(
                            "Derive the Quadratic Formula by completing the square method.",
                            "Solve reciprocal and exponential equations reducible to quadratic form."
                        ),
                        tip = "Completing the square derivation of the quadratic formula is a classic Section C question."
                    ),
                    ch(
                        id = "math_10_ch30",
                        num = 30,
                        title = "Introduction to Trigonometry",
                        summary = "Degree & radian measure, arc length l = rθ, trigonometric ratios, fundamental identities, and heights & distances.",
                        weightage = 16,
                        concepts = listOf(
                            "π radians = 180° ⇒ 1 radian ≈ 57.296°.",
                            "sin²θ + cos²θ = 1 ; 1 + tan²θ = sec²θ ; 1 + cot²θ = csc²θ.",
                            "All Students Take Coffee rule gives signs in Quadrants I–IV."
                        ),
                        formulas = listOf(
                            "l = r·θ  (θ in radians)",
                            "sin²θ + cos²θ = 1",
                            "1 + tan²θ = sec²θ",
                            "1 + cot²θ = csc²θ"
                        ),
                        shorts = listOf(
                            BoardQuestion("Convert 135° into radians.", "135° × (π / 180°) = 3π / 4 radians."),
                            BoardQuestion("Prove (1 − sin²θ)(1 + tan²θ) = 1.", "LHS = cos²θ · sec²θ = cos²θ · (1/cos²θ) = 1 = RHS.")
                        ),
                        longs = listOf(
                            "Prove trigonometric identities and solve right-angled triangle elevation/depression problems."
                        ),
                        tip = "Write exact values of sin, cos, tan for 0°, 30°, 45°, 60°, 90° on rough sheet at exam start."
                    )
                )
            ),
            SubjectInfo(
                id = "bio_10",
                name = "Biology",
                classLevel = ClassLevel.CLASS_10,
                textbookCode = "STBB-BIO-10",
                totalMarks = 75,
                mcqMarks = 15,
                shortMarks = 30,
                longMarks = 30,
                description = "Gaseous exchange, homeostasis, coordination & control, support & movement, reproduction, inheritance (Mendel), and biotechnology.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.SCIENCE_BIO),
                chapters = listOf(
                    ch(
                        id = "bio_10_ch11",
                        num = 11,
                        title = "Homeostasis & Kidney Function",
                        summary = "Osmoregulation, thermoregulation, human urinary system, nephron structure, ultrafiltration, selective reabsorption, and dialysis.",
                        weightage = 16,
                        concepts = listOf(
                            "Nephron is the structural and functional unit of the kidney.",
                            "Three steps of urine formation: Pressure Filtration (Bowman's capsule), Selective Reabsorption, Tubular Secretion.",
                            "Dialysis removes metabolic wastes when kidneys fail."
                        ),
                        formulas = listOf(
                            "Renal Cortex → Renal Medulla → Renal Pelvis → Ureter → Bladder → Urethra"
                        ),
                        shorts = listOf(
                            BoardQuestion("Define Homeostasis.", "Maintenance of a constant internal environment of the body despite external fluctuations."),
                            BoardQuestion("What is Lithotripsy?", "Non-surgical breakup of kidney stones using focused shockwaves.")
                        ),
                        longs = listOf(
                            "Describe the structure of a Nephron and steps of urine formation with diagram.",
                            "Explain osmoregulation in plants (Hydrophytes, Xerophytes, Halophytes)."
                        ),
                        tip = "Labeled diagram of a Nephron carries 3–4 marks in BISE Larkana Section C."
                    )
                )
            ),
            SubjectInfo(
                id = "cs_10",
                name = "Computer Science",
                classLevel = ClassLevel.CLASS_10,
                textbookCode = "STBB-CS-10",
                totalMarks = 75,
                mcqMarks = 15,
                shortMarks = 30,
                longMarks = 30,
                description = "Problem solving & algorithms, C programming fundamentals, I/O functions, conditional logic, loops, functions, and digital logic gates.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.SCIENCE_CS),
                chapters = listOf(
                    ch(
                        id = "cs_10_ch3",
                        num = 3,
                        title = "C Programming & Logic Gates",
                        summary = "C program structure, printf/scanf, if-else, for/while loops, AND/OR/NOT/NAND/NOR truth tables and Boolean logic.",
                        weightage = 20,
                        concepts = listOf(
                            "Every C program begins execution from main().",
                            "Format specifiers: %d (int), %f (float), %c (char).",
                            "NAND and NOR are universal logic gates."
                        ),
                        formulas = listOf(
                            "AND: Y = A·B | OR: Y = A+B | NOT: Y = Ā | NAND: Y = (A·B)'"
                        ),
                        shorts = listOf(
                            BoardQuestion("Write the truth table of NAND gate.", "0,0→1; 0,1→1; 1,0→1; 1,1→0."),
                            BoardQuestion("Differentiate between while and do-while loops.", "while checks condition before execution (entry-controlled); do-while executes at least once before checking condition (exit-controlled).")
                        ),
                        longs = listOf(
                            "Write a C program to print multiplication table or find largest of three numbers.",
                            "Explain AND, OR, NOT, NAND, and NOR gates with symbols and truth tables."
                        ),
                        tip = "Always include #include <stdio.h> and return 0; in C programs."
                    )
                )
            ),
            SubjectInfo(
                id = "pst_10",
                name = "Pakistan Studies",
                classLevel = ClassLevel.CLASS_10,
                textbookCode = "STBB-PST-10",
                totalMarks = 75,
                mcqMarks = 15,
                shortMarks = 30,
                longMarks = 30,
                description = "Ideological basis of Pakistan, making of Pakistan (1940–1947), constitutional development, geography, natural resources, and foreign policy.",
                isCompulsory = true,
                applicableGroups = setOf(AcademicGroup.SCIENCE_BIO, AcademicGroup.SCIENCE_CS, AcademicGroup.GENERAL_ARTS),
                chapters = listOf(
                    ch(
                        id = "pst_10_ch1",
                        num = 1,
                        title = "Ideological Basis & Making of Pakistan",
                        summary = "Two-Nation Theory, Allama Iqbal's Allahabad Address (1930), Lahore Resolution (1940), 3rd June Plan, and Independence (14 August 1947).",
                        weightage = 25,
                        concepts = listOf(
                            "Lahore Resolution was passed on 23 March 1940 at Minto Park, Lahore, moved by A.K. Fazlul Haq.",
                            "Sindh Assembly was the first provincial assembly to pass the Pakistan Resolution (1943) led by G.M. Syed.",
                            "Quaid-e-Azam addressed the Constituent Assembly on 11 August 1947."
                        ),
                        formulas = listOf(
                            "Timeline: 1930 Allahabad → 1940 Lahore → 1946 Cabinet Mission → 1947 Independence"
                        ),
                        shorts = listOf(
                            BoardQuestion("What did Allama Iqbal propose in his 1930 Allahabad Address?", "He proposed the amalgamation of Punjab, NWFP, Sindh, and Balochistan into a single Muslim state."),
                            BoardQuestion("State 3 key points of the Objectives Resolution 1949.", "1. Sovereignty belongs to Allah alone, 2. Democracy, freedom & social justice per Islam, 3. Fundamental rights & minority protection guaranteed.")
                        ),
                        longs = listOf(
                            "Discuss the Two-Nation Theory in the light of Quaid-e-Azam's and Allama Iqbal's statements.",
                            "Explain the key features of the 1973 Constitution of Pakistan."
                        ),
                        tip = "Use bullet points with exact historical dates in Section B & C."
                    )
                )
            ),
            SubjectInfo(
                id = "eng_10",
                name = "English",
                classLevel = ClassLevel.CLASS_10,
                textbookCode = "STBB-ENG-10",
                totalMarks = 75,
                mcqMarks = 15,
                shortMarks = 30,
                longMarks = 30,
                description = "STBB Class 10 prose, poems, idioms, conditional sentences, essays, precis writing, and comprehension.",
                isCompulsory = true,
                applicableGroups = setOf(AcademicGroup.SCIENCE_BIO, AcademicGroup.SCIENCE_CS, AcademicGroup.GENERAL_ARTS),
                chapters = listOf(
                    ch(
                        id = "eng_10_ch1",
                        num = 1,
                        title = "Voice of God & Dignity of Work",
                        summary = "Poetic analysis of 'The Voice of God' by Louis I. Newman, dignity of manual labor, and moral lessons from STBB Class 10.",
                        weightage = 20,
                        concepts = listOf(
                            "God dwells among common humanity, not isolated towers.",
                            "Manual labor and honest earning are praised in Islamic history and modern society."
                        ),
                        formulas = listOf(
                            "Grammar: Type 1, 2, 3 Conditionals & Idiomatic Phrases"
                        ),
                        shorts = listOf(
                            BoardQuestion("Why did the poet climb the steeple in 'The Voice of God'?", "He climbed the highest steeple hoping to hear God's voice closer to heaven, only to be told to go down among the people."),
                            BoardQuestion("Who is the author of 'The Voice of God'?", "Louis I. Newman.")
                        ),
                        longs = listOf(
                            "Write a character sketch or central idea of 'The Voice of God'.",
                            "Write a comprehensive essay on 'Importance of Technical Education in Sindh'."
                        ),
                        tip = "Learn 15 common idioms and their sentence usages for Section B."
                    )
                )
            ),

            // ==================== CLASS 11 (HSC PART I) ====================
            SubjectInfo(
                id = "phy_11",
                name = "Physics",
                classLevel = ClassLevel.CLASS_11,
                textbookCode = "STBB-PHY-11",
                totalMarks = 85,
                mcqMarks = 17,
                shortMarks = 34,
                longMarks = 34,
                description = "Scope of physics, scalars & vectors, motion & projectile motion, work/energy, rotational dynamics, fluid dynamics, waves, and physical optics.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.PRE_MEDICAL, AcademicGroup.PRE_ENGINEERING, AcademicGroup.ICS),
                chapters = listOf(
                    ch(
                        id = "phy_11_ch2",
                        num = 2,
                        title = "Scalars & Vectors",
                        summary = "Rectangular components, scalar (dot) product, vector (cross) product, torque, and equilibrium conditions.",
                        weightage = 14,
                        concepts = listOf(
                            "Dot product A·B = AB cosθ produces a scalar (e.g., Work = F·d); commutative A·B = B·A.",
                            "Cross product A×B = AB sinθ n̂ produces a vector perpendicular to both (e.g., Torque τ = r × F).",
                            "Two conditions of equilibrium: ΣF = 0 (translational) and Στ = 0 (rotational)."
                        ),
                        formulas = listOf(
                            "R = √(Rx² + Ry²)  ;  θ = tan⁻¹(Ry / Rx)",
                            "A·B = AxBx + AyBy + AzBz = AB cosθ",
                            "|A×B| = AB sinθ  (Area of parallelogram)"
                        ),
                        shorts = listOf(
                            BoardQuestion("Show that A·B = B·A.", "A·B = AB cosθ = BA cosθ = B·A, proving dot product is commutative."),
                            BoardQuestion("If |A + B| = |A − B|, find the angle between A and B.", "Squaring both sides gives 4AB cosθ = 0 ⇒ cosθ = 0 ⇒ θ = 90°.")
                        ),
                        longs = listOf(
                            "Explain addition of vectors by rectangular components and derive magnitude & direction of resultant.",
                            "Define Vector Product with four properties and physical examples."
                        ),
                        tip = "Determinant method for A×B = (AyBz − AzBy)i − (AxBz − AzBx)j + (AxBy − AyBx)k is a Section B staple."
                    ),
                    ch(
                        id = "phy_11_ch3",
                        num = 3,
                        title = "Motion & Projectile Motion",
                        summary = "Laws of motion, elastic vs inelastic collisions in 1D, and 2D projectile motion (time of flight, max height, horizontal range).",
                        weightage = 15,
                        concepts = listOf(
                            "Horizontal velocity vx = v₀ cosθ stays constant (ignoring air resistance); vertical motion has ay = −g.",
                            "Maximum range occurs at θ = 45°.",
                            "Complementary angles θ and (90° − θ) yield the exact same horizontal range."
                        ),
                        formulas = listOf(
                            "H = v₀² sin²θ / (2g)",
                            "T = 2 v₀ sinθ / g",
                            "R = v₀² sin(2θ) / g"
                        ),
                        shorts = listOf(
                            BoardQuestion("At what angle is projectile range equal to maximum height?", "R = H ⇒ v₀²(2sinθcosθ)/g = v₀²sin²θ/(2g) ⇒ tanθ = 4 ⇒ θ ≈ 76°."),
                            BoardQuestion("Prove that range is same for 30° and 60°.", "sin(2×30°) = sin60° and sin(2×60°) = sin120° = sin60°.")
                        ),
                        longs = listOf(
                            "Derive formulas for Maximum Height, Time of Flight, and Horizontal Range of a projectile.",
                            "Derive final velocities of two bodies undergoing 1D elastic collision."
                        ),
                        tip = "Both Projectile Motion and 1D Elastic Collision derivations are high-probability BISE Larkana Long Questions."
                    )
                )
            ),
            SubjectInfo(
                id = "chem_11",
                name = "Chemistry",
                classLevel = ClassLevel.CLASS_11,
                textbookCode = "STBB-CHM-11",
                totalMarks = 85,
                mcqMarks = 17,
                shortMarks = 34,
                longMarks = 34,
                description = "Stoichiometry, atomic structure, theories of covalent bonding (VSEPR, VBT, MOT), states of matter, chemical equilibrium, kinetics, and thermochemistry.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.PRE_MEDICAL, AcademicGroup.PRE_ENGINEERING),
                chapters = listOf(
                    ch(
                        id = "chem_11_ch1",
                        num = 1,
                        title = "Stoichiometry",
                        summary = "Mole & molar volume (22.4 dm³ at STP), limiting reactant, excess reactant, theoretical vs actual yield, and % yield.",
                        weightage = 12,
                        concepts = listOf(
                            "1 mole of any ideal gas at STP (0°C, 1 atm) occupies 22.414 dm³.",
                            "Limiting reactant is consumed completely first and controls the amount of product formed.",
                            "% Yield = (Actual Yield / Theoretical Yield) × 100."
                        ),
                        formulas = listOf(
                            "PV = nRT  (R = 0.0821 atm·dm³·mol⁻¹·K⁻¹)",
                            "% Yield = (Actual / Theoretical) × 100"
                        ),
                        shorts = listOf(
                            BoardQuestion("Why is actual yield usually less than theoretical yield?", "Due to side reactions, mechanical loss during filtration/transfer, and reversible reaction equilibrium."),
                            BoardQuestion("Define Limiting Reactant.", "The reactant present in lesser stoichiometric proportion that gets completely used up first, limiting product quantity.")
                        ),
                        longs = listOf(
                            "Solve stoichiometry numericals involving limiting reactant and percentage yield."
                        ),
                        tip = "Always write a balanced chemical equation first before finding the limiting reactant."
                    ),
                    ch(
                        id = "chem_11_ch3",
                        num = 3,
                        title = "Theories of Covalent Bonding & Shapes",
                        summary = "VSEPR theory, Valence Bond Theory (sigma/pi bonds), sp³/sp²/sp hybridization, and Molecular Orbital Theory (MOT).",
                        weightage = 16,
                        concepts = listOf(
                            "Repulsion order: Lone pair–Lone pair > Lone pair–Bond pair > Bond pair–Bond pair.",
                            "sp³ (tetrahedral, 109.5° in CH₄), sp² (trigonal planar, 120° in C₂H₄), sp (linear, 180° in C₂H₂).",
                            "MOT explains paramagnetism of O₂ (2 unpaired electrons in π*2p orbitals)."
                        ),
                        formulas = listOf(
                            "Bond Order = (Bonding e⁻ − Antibonding e⁻) / 2"
                        ),
                        shorts = listOf(
                            BoardQuestion("Why is bond angle in H₂O 104.5° instead of 109.5°?", "Oxygen has 2 lone pairs whose stronger lone pair–lone pair and lone pair–bond pair repulsions compress the H–O–H angle."),
                            BoardQuestion("Why is a Sigma bond stronger than a Pi bond?", "Sigma bond forms by head-on overlapping with greater electron density along the internuclear axis; Pi bond forms by sidewise overlap.")
                        ),
                        longs = listOf(
                            "Draw and explain the Molecular Orbital diagram of O₂ and N₂ and calculate their bond orders.",
                            "Explain sp³, sp², and sp hybridization with examples of CH₄, C₂H₄, and C₂H₂."
                        ),
                        tip = "MOT diagram of O₂ vs N₂ is one of the highest-yield questions in HSC Part I Chemistry."
                    )
                )
            ),
            SubjectInfo(
                id = "bio_11",
                name = "Biology",
                classLevel = ClassLevel.CLASS_11,
                textbookCode = "STBB-BIO-11",
                totalMarks = 85,
                mcqMarks = 17,
                shortMarks = 34,
                longMarks = 34,
                description = "Biological molecules, enzymes, cell structure, variety of life, prokaryotes, protists, fungi, plantae, animalia, bioenergetics, and nutrition.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.PRE_MEDICAL),
                chapters = listOf(
                    ch(
                        id = "bio_11_ch2",
                        num = 2,
                        title = "Biological Molecules & Enzymes",
                        summary = "Water properties, carbohydrates, lipids, proteins (primary to quaternary structure), nucleic acids (DNA/RNA), and enzyme kinetics.",
                        weightage = 16,
                        concepts = listOf(
                            "Peptide bond links amino acids; Phosphodiester bond links nucleotides in DNA/RNA.",
                            "Lock & Key Model (Emil Fischer) vs Induced Fit Model (Koshland) of enzyme action.",
                            "Enzymes lower activation energy without being consumed."
                        ),
                        formulas = listOf(
                            "DNA Base Pairing: A = T (2 H-bonds), G ≡ C (3 H-bonds)"
                        ),
                        shorts = listOf(
                            BoardQuestion("Differentiate between Competitive and Non-Competitive inhibition.", "Competitive inhibitor binds the active site mimicking substrate; Non-competitive binds allosteric site altering enzyme shape."),
                            BoardQuestion("Why is water an ideal biological solvent?", "Due to polarity and hydrogen bonding, water dissolves ionic and polar molecules readily.")
                        ),
                        longs = listOf(
                            "Describe Watson & Crick structure of DNA and types of RNA.",
                            "Explain factors affecting enzyme activity: temperature, pH, substrate & enzyme concentration."
                        ),
                        tip = "Include graphs of Temperature vs Rate and pH vs Rate in Enzyme long answers."
                    )
                )
            ),
            SubjectInfo(
                id = "math_11",
                name = "Mathematics",
                classLevel = ClassLevel.CLASS_11,
                textbookCode = "STBB-MTH-11",
                totalMarks = 100,
                mcqMarks = 20,
                shortMarks = 40,
                longMarks = 40,
                description = "Complex numbers, matrices & determinants, vectors, sequences & series, permutations & probability, mathematical induction, and trigonometry.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.PRE_ENGINEERING, AcademicGroup.ICS),
                chapters = listOf(
                    ch(
                        id = "math_11_ch2",
                        num = 2,
                        title = "Matrices & Determinants",
                        summary = "Row/column operations, inverse of 3×3 matrix, determinant properties, Cramer's rule, and echelon/reduced echelon form.",
                        weightage = 15,
                        concepts = listOf(
                            "A square matrix A is singular if |A| = 0 and non-singular if |A| ≠ 0.",
                            "Inverse A⁻¹ = Adj(A) / |A| exists only when |A| ≠ 0.",
                            "Cramer's Rule solves AX = B using xi = |Ai| / |A|."
                        ),
                        formulas = listOf(
                            "A⁻¹ = Adj(A) / |A|",
                            "(AB)⁻¹ = B⁻¹ · A⁻¹",
                            "(AB)ᵗ = Bᵗ · Aᵗ"
                        ),
                        shorts = listOf(
                            BoardQuestion("Define Skew-Symmetric and Hermitian matrices.", "Skew-Symmetric: Aᵗ = −A. Hermitian: (Ā)ᵗ = A."),
                            BoardQuestion("Find value of k if [[2, k], [4, 6]] is singular.", "12 − 4k = 0 ⇒ k = 3.")
                        ),
                        longs = listOf(
                            "Solve a 3-variable linear system using Cramer's Rule and Matrix Inversion Method.",
                            "Evaluate 3×3 and 4×4 determinants using row/column properties without full expansion."
                        ),
                        tip = "Verify your Cramer's Rule x, y, z answers by plugging back into the original equations!"
                    )
                )
            ),
            SubjectInfo(
                id = "cs_11",
                name = "Computer Science",
                classLevel = ClassLevel.CLASS_11,
                textbookCode = "STBB-CS-11",
                totalMarks = 75,
                mcqMarks = 15,
                shortMarks = 30,
                longMarks = 30,
                description = "IT basics, computer architecture, OSI model, operating systems, number systems, and database management fundamentals.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.ICS),
                chapters = listOf(
                    ch(
                        id = "cs_11_ch4",
                        num = 4,
                        title = "OSI Model & Computer Architecture",
                        summary = "7 layers of OSI reference model, TCP/IP protocols, Fetch-Decode-Execute cycle, registers, and buses.",
                        weightage = 20,
                        concepts = listOf(
                            "OSI 7 Layers (Bottom to Top): Physical, Data Link, Network, Transport, Session, Presentation, Application.",
                            "Program Counter (PC) holds address of next instruction; IR holds current instruction.",
                            "TCP is connection-oriented reliable transport; UDP is connectionless fast transport."
                        ),
                        formulas = listOf(
                            "Instruction Cycle: Fetch → Decode → Execute → Store"
                        ),
                        shorts = listOf(
                            BoardQuestion("State the functions of Network and Transport layers.", "Network layer handles logical IP addressing and routing; Transport layer provides end-to-end delivery and error control (TCP/UDP)."),
                            BoardQuestion("What is the role of Accumulator and MAR?", "Accumulator stores intermediate ALU results; MAR holds memory address being read or written.")
                        ),
                        longs = listOf(
                            "Explain all 7 layers of the OSI Reference Model with protocols and devices at each layer."
                        ),
                        tip = "Use mnemonic 'Please Do Not Throw Sausage Pizza Away' to list OSI layers cleanly."
                    )
                )
            ),
            SubjectInfo(
                id = "eng_11",
                name = "English",
                classLevel = ClassLevel.CLASS_11,
                textbookCode = "STBB-ENG-11",
                totalMarks = 100,
                mcqMarks = 20,
                shortMarks = 40,
                longMarks = 40,
                description = "STBB XI prose, poetry (Wordsworth, Shelley, Keats), one-act play 'A Visit to a Small Planet', essays, and unseen comprehension.",
                isCompulsory = true,
                applicableGroups = setOf(AcademicGroup.PRE_MEDICAL, AcademicGroup.PRE_ENGINEERING, AcademicGroup.ICS, AcademicGroup.COMMERCE, AcademicGroup.GENERAL_ARTS),
                chapters = listOf(
                    ch(
                        id = "eng_11_ch1",
                        num = 1,
                        title = "Quaid on 11th August 1947 & Poetry",
                        summary = "Quaid-e-Azam's historic address to the Constituent Assembly, plus 'Ozymandias' and 'The Character of a Happy Life'.",
                        weightage = 25,
                        concepts = listOf(
                            "Quaid highlighted eliminating bribery, corruption, black-marketing, and nepotism.",
                            "Religious freedom: 'You are free to go to your temples, you are free to go to your mosques.'",
                            "'Ozymandias' illustrates the impermanence of arrogant worldly power."
                        ),
                        formulas = listOf(
                            "Essay Structure: Introduction → 3 Body Paragraphs → Conclusion"
                        ),
                        shorts = listOf(
                            BoardQuestion("What were the three evils Quaid-e-Azam warned against on 11 August 1947?", "Bribery & corruption, black-marketing, and nepotism & jobbery."),
                            BoardQuestion("What is the theme of 'Ozymandias' by P.B. Shelley?", "Human pride and political power are temporary; art and nature outlast tyrants.")
                        ),
                        longs = listOf(
                            "Summarize Quaid-e-Azam's vision for Pakistan from his 11 August 1947 address.",
                            "Write a critical appreciation of 'The Character of a Happy Life'."
                        ),
                        tip = "Always reference the poet/author name in the opening sentence of every answer."
                    )
                )
            ),

            // ==================== CLASS 12 (HSC PART II) ====================
            SubjectInfo(
                id = "phy_12",
                name = "Physics",
                classLevel = ClassLevel.CLASS_12,
                textbookCode = "STBB-PHY-12",
                totalMarks = 85,
                mcqMarks = 17,
                shortMarks = 34,
                longMarks = 34,
                description = "Heat & thermodynamics, electrostatics, current electricity, electromagnetism, electromagnetic induction, modern physics, atomic spectra, and nuclear physics.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.PRE_MEDICAL, AcademicGroup.PRE_ENGINEERING, AcademicGroup.ICS),
                chapters = listOf(
                    ch(
                        id = "phy_12_ch11",
                        num = 11,
                        title = "Heat & Thermodynamics",
                        summary = "Kinetic theory of gases, First & Second Laws of Thermodynamics, Carnot cycle & efficiency, Cp − Cv = R, and entropy.",
                        weightage = 15,
                        concepts = listOf(
                            "First Law: ΔQ = ΔU + ΔW (conservation of energy).",
                            "Cp − Cv = R (universal gas constant = 8.314 J/mol·K).",
                            "Carnot engine efficiency η = 1 − (T₂ / T₁) where T₁, T₂ are in Kelvin."
                        ),
                        formulas = listOf(
                            "ΔQ = ΔU + P·ΔV",
                            "Cp − Cv = R",
                            "η = (1 − T₂ / T₁) × 100%",
                            "ΔS = ΔQ / T"
                        ),
                        shorts = listOf(
                            BoardQuestion("Why is Cp greater than Cv?", "At constant pressure, supplied heat both raises internal energy (temperature) and performs external expansion work PΔV."),
                            BoardQuestion("Can a Carnot engine have 100% efficiency?", "Only if the cold sink T₂ = 0 K (absolute zero), which is physically impossible.")
                        ),
                        longs = listOf(
                            "Derive Cp − Cv = R using the First Law of Thermodynamics.",
                            "Explain the four processes of a Carnot Cycle with P-V diagram and derive efficiency."
                        ),
                        tip = "Always convert °C to Kelvin (K = °C + 273) before solving Carnot efficiency numericals!"
                    ),
                    ch(
                        id = "phy_12_ch18",
                        num = 18,
                        title = "Dawn of Modern Physics & Nuclear",
                        summary = "Photoelectric effect, Einstein's photon equation, Compton effect, de Broglie wavelength, half-life, fission, and fusion.",
                        weightage = 16,
                        concepts = listOf(
                            "Photoelectric emission occurs only above threshold frequency f₀; max KE depends on frequency, not intensity.",
                            "λ = h / (m·v) shows wave-particle duality of matter.",
                            "Half-life T₁/₂ = 0.693 / λ."
                        ),
                        formulas = listOf(
                            "E = h·f = φ + ½ m·vmax²",
                            "λ = h / p",
                            "E = Δm · c²",
                            "T₁/₂ = 0.693 / λ"
                        ),
                        shorts = listOf(
                            BoardQuestion("Define Threshold Frequency and Work Function.", "Threshold frequency is the minimum frequency required to eject photoelectrons; Work function φ = hf₀ is the minimum energy needed."),
                            BoardQuestion("State Mass Defect and Binding Energy.", "Mass defect is the difference between total nucleon mass and actual nuclear mass; Binding energy Δmc² holds the nucleus together.")
                        ),
                        longs = listOf(
                            "Explain Photoelectric Effect experimental results and Einstein's quantum explanation.",
                            "Describe Compton Scattering and derive the Compton shift formula."
                        ),
                        tip = "Use eV to Joule conversion (1 eV = 1.6 × 10⁻¹⁹ J) carefully in Modern Physics numericals."
                    )
                )
            ),
            SubjectInfo(
                id = "chem_12",
                name = "Chemistry",
                classLevel = ClassLevel.CLASS_12,
                textbookCode = "STBB-CHM-12",
                totalMarks = 85,
                mcqMarks = 17,
                shortMarks = 34,
                longMarks = 34,
                description = "s- and p-block elements, d-block transition elements, organic chemistry, hydrocarbons, alkyl halides, alcohols/phenols, carbonyls, and carboxylic acids.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.PRE_MEDICAL, AcademicGroup.PRE_ENGINEERING),
                chapters = listOf(
                    ch(
                        id = "chem_12_ch7",
                        num = 7,
                        title = "Chemistry of Hydrocarbons & Benzene",
                        summary = "Alkanes, alkenes, alkynes, Markovnikov's rule, aromaticity, structure of benzene, and electrophilic substitution reactions.",
                        weightage = 18,
                        concepts = listOf(
                            "Markovnikov's Rule: Negative part of addendum adds to the carbon with fewer hydrogen atoms.",
                            "Benzene has 6 delocalized π-electrons (Hückel 4n + 2 rule, n = 1) giving extra resonance stability.",
                            "Electrophilic substitutions of benzene: Nitration, Sulphonation, Halogenation, Friedel-Crafts Alkylation/Acylation."
                        ),
                        formulas = listOf(
                            "C₆H₆ + HNO₃ —(H₂SO₄, 55°C)→ C₆H₅NO₂ + H₂O"
                        ),
                        shorts = listOf(
                            BoardQuestion("Why does benzene undergo substitution rather than addition reactions?", "To preserve its stable aromatic delocalized π-electron sextet."),
                            BoardQuestion("Give IUPAC name of CH₃-CH=CH-CH₃.", "But-2-ene.")
                        ),
                        longs = listOf(
                            "Explain the mechanism of Friedel-Crafts Alkylation and Nitration of Benzene.",
                            "Describe preparation and reactions of Ethene and Ethyne."
                        ),
                        tip = "Always state catalysts and temperature conditions above reaction arrows in Organic Chemistry!"
                    )
                )
            ),
            SubjectInfo(
                id = "math_12",
                name = "Mathematics",
                classLevel = ClassLevel.CLASS_12,
                textbookCode = "STBB-MTH-12",
                totalMarks = 100,
                mcqMarks = 20,
                shortMarks = 40,
                longMarks = 40,
                description = "Functions & limits, differentiation, higher-order derivatives, integration, plane analytic geometry (straight line & circle), conic sections, and differential equations.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.PRE_ENGINEERING, AcademicGroup.ICS),
                chapters = listOf(
                    ch(
                        id = "math_12_ch3",
                        num = 3,
                        title = "Differentiation & Integration",
                        summary = "Derivatives by first principle, chain rule, maxima/minima, indefinite & definite integrals, integration by parts, and area under curves.",
                        weightage = 28,
                        concepts = listOf(
                            "Derivative represents instantaneous rate of change / slope of tangent.",
                            "At relative extrema, f'(x) = 0; f''(x) < 0 gives local maximum, f''(x) > 0 gives local minimum.",
                            "Integration is the anti-derivative process; ∫ u dv = u·v − ∫ v du (LIATE rule)."
                        ),
                        formulas = listOf(
                            "d/dx(xⁿ) = n·xⁿ⁻¹  ;  d/dx(eˣ) = eˣ  ;  d/dx(ln x) = 1/x",
                            "∫ xⁿ dx = xⁿ⁺¹ / (n+1) + C  (n ≠ −1)",
                            "∫ₐᵇ f(x) dx = F(b) − F(a)"
                        ),
                        shorts = listOf(
                            BoardQuestion("Differentiate y = e^(sin x) with respect to x.", "dy/dx = e^(sin x) · cos x."),
                            BoardQuestion("Evaluate ∫₀^(π/2) cos x dx.", "[sin x]₀^(π/2) = sin(π/2) − sin(0) = 1 − 0 = 1.")
                        ),
                        longs = listOf(
                            "Find derivative of sin(x) or √x using First Principle (ab-initio method).",
                            "Evaluate definite integrals using substitution and integration by parts."
                        ),
                        tip = "Never forget '+ C' in indefinite integrals — BISE marking deducts 0.5–1 mark per omission!"
                    )
                )
            ),
            SubjectInfo(
                id = "bio_12",
                name = "Biology",
                classLevel = ClassLevel.CLASS_12,
                textbookCode = "STBB-BIO-12",
                totalMarks = 85,
                mcqMarks = 17,
                shortMarks = 34,
                longMarks = 34,
                description = "Homeostasis, support & movement, coordination & control, reproduction, growth & development, chromosomes & DNA, cell cycle, variation & genetics, and biotechnology.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.PRE_MEDICAL),
                chapters = listOf(
                    ch(
                        id = "bio_12_ch20",
                        num = 20,
                        title = "Chromosomes, DNA & Genetics",
                        summary = "Semi-conservative DNA replication (Meselson-Stahl), transcription, translation, genetic code, Mendel's laws, and PCR/recombinant DNA.",
                        weightage = 18,
                        concepts = listOf(
                            "DNA Polymerase III synthesizes new DNA strand in 5' → 3' direction.",
                            "Central Dogma: DNA —(Transcription)→ mRNA —(Translation)→ Protein.",
                            "AUG is the start codon (Methionine); UAA, UAG, UGA are stop codons."
                        ),
                        formulas = listOf(
                            "Mendel Dihybrid Ratio = 9 : 3 : 3 : 1"
                        ),
                        shorts = listOf(
                            BoardQuestion("Differentiate between Leading and Lagging strand in DNA replication.", "Leading strand is synthesized continuously toward the replication fork; Lagging strand is synthesized discontinuously as Okazaki fragments."),
                            BoardQuestion("What are Okazaki fragments?", "Short DNA segments (100–200 nucleotides in eukaryotes) formed on the lagging strand during replication, later joined by DNA Ligase.")
                        ),
                        longs = listOf(
                            "Describe the Meselson-Stahl experiment proving semi-conservative replication of DNA.",
                            "Explain transcription and translation in protein synthesis."
                        ),
                        tip = "Draw neat replication fork diagrams showing Helicase, Primase, DNA Polymerase, and Ligase."
                    )
                )
            ),
            SubjectInfo(
                id = "cs_12",
                name = "Computer Science",
                classLevel = ClassLevel.CLASS_12,
                textbookCode = "STBB-CS-12",
                totalMarks = 75,
                mcqMarks = 15,
                shortMarks = 30,
                longMarks = 30,
                description = "C++ / OOP programming, control structures, arrays, functions, file handling, and RDBMS / SQL database design.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.ICS),
                chapters = listOf(
                    ch(
                        id = "cs_12_ch6",
                        num = 6,
                        title = "Database Systems & SQL Normalization",
                        summary = "Primary & foreign keys, ERD modeling, 1NF/2NF/3NF normalization, and SQL SELECT, INSERT, UPDATE, JOIN queries.",
                        weightage = 22,
                        concepts = listOf(
                            "Primary Key uniquely identifies each tuple and cannot be NULL.",
                            "1NF removes repeating groups (atomic values); 2NF removes partial dependency; 3NF removes transitive dependency."
                        ),
                        formulas = listOf(
                            "SELECT col1, col2 FROM table WHERE condition ORDER BY col1 ASC;"
                        ),
                        shorts = listOf(
                            BoardQuestion("Differentiate between Primary Key and Foreign Key.", "Primary key uniquely identifies a record in its own table; Foreign key references a primary key in another table to enforce referential integrity."),
                            BoardQuestion("What is Transitive Dependency?", "When a non-key attribute depends on another non-key attribute rather than directly on the primary key.")
                        ),
                        longs = listOf(
                            "Explain 1NF, 2NF, and 3NF normalization with a student-course table example."
                        ),
                        tip = "Write exact SQL keywords in uppercase (SELECT, FROM, WHERE) for clarity."
                    )
                )
            ),
            SubjectInfo(
                id = "com_11",
                name = "Principles of Accounting",
                classLevel = ClassLevel.CLASS_11,
                textbookCode = "STBB-ACC-11",
                totalMarks = 100,
                mcqMarks = 20,
                shortMarks = 40,
                longMarks = 40,
                description = "Accounting equation, double-entry system, general journal, ledger, trial balance, cash book, and financial statements.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.COMMERCE),
                chapters = listOf(
                    ch(
                        id = "com_11_ch1",
                        num = 1,
                        title = "Accounting Equation & Double Entry",
                        summary = "Assets = Liabilities + Owner's Equity, debit/credit rules, general journal entries, and posting to T-accounts.",
                        weightage = 25,
                        concepts = listOf(
                            "Assets & Expenses increase on Debit, decrease on Credit.",
                            "Liabilities, Capital & Revenue increase on Credit, decrease on Debit."
                        ),
                        formulas = listOf(
                            "Assets = Liabilities + Owner's Equity"
                        ),
                        shorts = listOf(
                            BoardQuestion("State the Accounting Equation.", "Assets = Liabilities + Capital (Owner's Equity)."),
                            BoardQuestion("What is a Trial Balance?", "A statement listing all ledger debit and credit balances on a specific date to check arithmetical accuracy.")
                        ),
                        longs = listOf(
                            "Record journal entries, post to General Ledger, and prepare a Trial Balance."
                        ),
                        tip = "Always verify Total Debits = Total Credits in Journal and Trial Balance problems."
                    )
                )
            ),
            SubjectInfo(
                id = "com_12",
                name = "Principles of Accounting",
                classLevel = ClassLevel.CLASS_12,
                textbookCode = "STBB-ACC-12",
                totalMarks = 100,
                mcqMarks = 20,
                shortMarks = 40,
                longMarks = 40,
                description = "Single-entry system, non-profit organizations, partnership formation/admission, depreciation, and company shares.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.COMMERCE),
                chapters = listOf(
                    ch(
                        id = "com_12_ch1",
                        num = 1,
                        title = "Partnership & Depreciation Accounting",
                        summary = "Profit distribution, goodwill valuation, straight-line & diminishing balance depreciation methods.",
                        weightage = 25,
                        concepts = listOf(
                            "Straight Line Depreciation = (Cost − Salvage Value) / Useful Life.",
                            "Goodwill represents intangible reputation value on admission/retirement of a partner."
                        ),
                        formulas = listOf(
                            "Annual Depreciation = (Cost − Scrap Value) / Estimated Life"
                        ),
                        shorts = listOf(
                            BoardQuestion("Differentiate between Straight-Line and Reducing Balance depreciation.", "Straight-line charges fixed annual depreciation on original cost; Reducing balance charges a fixed % on declining book value.")
                        ),
                        longs = listOf(
                            "Prepare Income & Expenditure Account and Balance Sheet for a non-profit organization."
                        ),
                        tip = "Show depreciation working notes clearly right below the main table."
                    )
                )
            ),
            SubjectInfo(
                id = "eng_12",
                name = "English",
                classLevel = ClassLevel.CLASS_12,
                textbookCode = "STBB-ENG-12",
                totalMarks = 100,
                mcqMarks = 20,
                shortMarks = 40,
                longMarks = 40,
                description = "STBB XII prose, poems ('The Seven Ages of Man', 'Say Not the Struggle Naught Availeth'), novel 'The Prisoner of Zenda', essays & precis.",
                isCompulsory = true,
                applicableGroups = setOf(AcademicGroup.PRE_MEDICAL, AcademicGroup.PRE_ENGINEERING, AcademicGroup.ICS, AcademicGroup.COMMERCE, AcademicGroup.GENERAL_ARTS),
                chapters = listOf(
                    ch(
                        id = "eng_12_ch1",
                        num = 1,
                        title = "Twenty Minutes with Mrs. Oakentubb & Novel",
                        summary = "Drama plot twists, 'The Seven Ages of Man' (Shakespeare), and key characters of 'The Prisoner of Zenda' (Rudolf Rassendyll, Flavia, Black Michael).",
                        weightage = 24,
                        concepts = listOf(
                            "Shakespeare divides human life into 7 stages from infant to second childishness.",
                            "Rudolf Rassendyll impersonates King Rudolf V to save the throne of Ruritania."
                        ),
                        formulas = listOf(
                            "Exam Breakdown: MCQs (20) + Short Qs (40) + Novel/Essay/Letter (40)"
                        ),
                        shorts = listOf(
                            BoardQuestion("Who was Rupert of Hentzau?", "A bold, cunning, and dangerous follower of Black Michael in 'The Prisoner of Zenda'."),
                            BoardQuestion("What are the seven stages in Shakespeare's poem?", "Infant, schoolboy, lover, soldier, justice, old pantaloon, and second childishness.")
                        ),
                        longs = listOf(
                            "Write a detailed character sketch of Rudolf Rassendyll or Princess Flavia."
                        ),
                        tip = "Prepare character sketches of Rassendyll, Flavia, Black Michael, and Colonel Sapt — one always appears."
                    )
                )
            ),
            SubjectInfo(
                id = "gen_9_10",
                name = "General Science & Math",
                classLevel = ClassLevel.CLASS_9,
                textbookCode = "STBB-GEN-09",
                totalMarks = 75,
                mcqMarks = 15,
                shortMarks = 30,
                longMarks = 30,
                description = "Everyday science, human body systems, environmental conservation, percentages, profit/loss, zakat, and basic algebra for General Group.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.GENERAL_ARTS),
                chapters = listOf(
                    ch(
                        id = "gen_9_ch1",
                        num = 1,
                        title = "Zakat, Ushr, Profit & Everyday Science",
                        summary = "Financial arithmetic (2.5% Zakat, 5%/10% Ushr, Profit/Loss %) and scientific method in daily life.",
                        weightage = 30,
                        concepts = listOf(
                            "Zakat rate on eligible savings (Nisab) is 2.5% per lunar year.",
                            "Ushr is 10% on rain-fed land and 5% on artificially irrigated land."
                        ),
                        formulas = listOf(
                            "Zakat = (2.5 / 100) × Total Eligible Wealth",
                            "Profit % = (Profit / Cost Price) × 100"
                        ),
                        shorts = listOf(
                            BoardQuestion("Calculate Zakat on Rs. 400,000.", "2.5% of 400,000 = Rs. 10,000.")
                        ),
                        longs = listOf(
                            "Solve multi-step word problems on Zakat, Ushr, and Compound Proportion."
                        ),
                        tip = "Double-check whether land is irrigated (5%) or rain-fed (10%) in Ushr problems."
                    )
                )
            ),
            SubjectInfo(
                id = "gen_10",
                name = "General Science & Math",
                classLevel = ClassLevel.CLASS_10,
                textbookCode = "STBB-GEN-10",
                totalMarks = 75,
                mcqMarks = 15,
                shortMarks = 30,
                longMarks = 30,
                description = "Energy, electronics, space science, matrices, linear graphs, and statistics for Class 10 General/Arts.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.GENERAL_ARTS),
                chapters = listOf(
                    ch(
                        id = "gen_10_ch1",
                        num = 1,
                        title = "Statistics: Mean, Median & Mode",
                        summary = "Frequency distribution, arithmetic mean, median, mode, and basic bar/pie charts.",
                        weightage = 25,
                        concepts = listOf(
                            "Mean = Σx / n; Median is middle value of ordered data; Mode is most frequent value."
                        ),
                        formulas = listOf(
                            "x̄ = Σfx / Σf"
                        ),
                        shorts = listOf(
                            BoardQuestion("Find the median of 4, 9, 2, 7, 5.", "Ordered: 2, 4, 5, 7, 9 → Median = 5.")
                        ),
                        longs = listOf(
                            "Compute Arithmetic Mean and Mode from a grouped frequency table."
                        ),
                        tip = "Always sort ungrouped numbers in ascending order before finding the Median."
                    )
                )
            ),
            SubjectInfo(
                id = "arts_11_12",
                name = "Civics & Economics",
                classLevel = ClassLevel.CLASS_11,
                textbookCode = "STBB-CIV-11",
                totalMarks = 100,
                mcqMarks = 20,
                shortMarks = 40,
                longMarks = 40,
                description = "Principles of Civics, state elements, citizenship, demand & supply laws, utility, and national income.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.GENERAL_ARTS, AcademicGroup.COMMERCE),
                chapters = listOf(
                    ch(
                        id = "arts_11_ch1",
                        num = 1,
                        title = "Law of Demand & Elements of State",
                        summary = "Inverse relationship between price and quantity demanded, and the 4 essential elements of a modern state.",
                        weightage = 25,
                        concepts = listOf(
                            "Law of Demand: Ceteris paribus, quantity demanded rises when price falls.",
                            "4 Elements of State: Population, Territory, Government, Sovereignty."
                        ),
                        formulas = listOf(
                            "Qd = a − bP"
                        ),
                        shorts = listOf(
                            BoardQuestion("What are the 4 elements of a State?", "Population, Definite Territory, Government, and Sovereignty.")
                        ),
                        longs = listOf(
                            "Explain the Law of Demand with schedule, diagram, and exceptions."
                        ),
                        tip = "Include a clean Price vs Quantity Demand Curve in Economics answers."
                    )
                )
            ),
            SubjectInfo(
                id = "arts_12",
                name = "Civics & Economics",
                classLevel = ClassLevel.CLASS_12,
                textbookCode = "STBB-CIV-12",
                totalMarks = 100,
                mcqMarks = 20,
                shortMarks = 40,
                longMarks = 40,
                description = "Constitutional development, local government in Sindh, money & banking, public finance, and economic development of Pakistan.",
                isCompulsory = false,
                applicableGroups = setOf(AcademicGroup.GENERAL_ARTS, AcademicGroup.COMMERCE),
                chapters = listOf(
                    ch(
                        id = "arts_12_ch1",
                        num = 1,
                        title = "Money, Banking & Public Finance",
                        summary = "Functions of money, commercial vs central banking (State Bank of Pakistan), taxation, and national budget.",
                        weightage = 24,
                        concepts = listOf(
                            "Functions of money: Medium of exchange, Measure of value, Store of value, Standard of deferred payments.",
                            "State Bank of Pakistan regulates monetary policy, issues currency, and acts as banker to the government."
                        ),
                        formulas = listOf(
                            "Quantity Theory of Money: M·V = P·T"
                        ),
                        shorts = listOf(
                            BoardQuestion("State two key functions of the State Bank of Pakistan.", "Issuing currency notes and controlling credit/monetary policy in Pakistan.")
                        ),
                        longs = listOf(
                            "Compare the functions of Commercial Banks and the Central Bank (SBP)."
                        ),
                        tip = "Use clear bulleted comparisons between Direct and Indirect Taxes."
                    )
                )
            ),
            SubjectInfo(
                id = "pst_12",
                name = "Pakistan Studies",
                classLevel = ClassLevel.CLASS_12,
                textbookCode = "STBB-PST-12",
                totalMarks = 50,
                mcqMarks = 10,
                shortMarks = 20,
                longMarks = 20,
                description = "Genesis of Pakistan, Islamic Republic & 1973 Constitution, Indus Basin system, agriculture, languages, and culture of Sindh & Pakistan.",
                isCompulsory = true,
                applicableGroups = setOf(AcademicGroup.PRE_MEDICAL, AcademicGroup.PRE_ENGINEERING, AcademicGroup.ICS, AcademicGroup.COMMERCE, AcademicGroup.GENERAL_ARTS),
                chapters = listOf(
                    ch(
                        id = "pst_12_ch1",
                        num = 1,
                        title = "Culture of Sindh & Pakistan",
                        summary = "Indus Valley Civilization (Mohenjo-daro near Larkana), Sindhi language & literature, Sufi heritage, and national integration.",
                        weightage = 25,
                        concepts = listOf(
                            "Mohenjo-daro in Larkana District is one of the earliest urban civilizations (c. 2500 BCE).",
                            "Indus Water Treaty (1960) allocated 3 western rivers (Indus, Jhelum, Chenab) to Pakistan."
                        ),
                        formulas = listOf(
                            "Marks: 10 MCQs + 20 Short + 20 Long = 50 Marks"
                        ),
                        shorts = listOf(
                            BoardQuestion("Where is Mohenjo-daro located and why is it famous?", "Located in Larkana District, Sindh on the right bank of the Indus River; famous for advanced Bronze Age urban planning, Great Bath, and drainage system.")
                        ),
                        longs = listOf(
                            "Describe the salient features of Sindhi culture, poetry, and Indus Valley heritage."
                        ),
                        tip = "Highlighting local Sindh/Indus heritage details enriches Cultural chapters."
                    )
                )
            )
        )
        CurriculumSyllabusSupplement.enrichSubjects(base)
    }

    fun subjectsFor(classLevel: ClassLevel, group: AcademicGroup): List<SubjectInfo> {
        val exact = allSubjects.filter {
            it.classLevel == classLevel && (it.isCompulsory || group in it.applicableGroups)
        }
        return if (exact.isNotEmpty()) exact else allSubjects.filter { it.classLevel == classLevel }
    }

    fun findSubject(subjectId: String): SubjectInfo? =
        allSubjects.firstOrNull { it.id == subjectId }

    fun findChapter(subjectId: String, chapterId: String): Pair<SubjectInfo, ChapterInfo>? {
        val subject = findSubject(subjectId) ?: return null
        val chapter = subject.chapters.firstOrNull { it.id == chapterId } ?: subject.chapters.firstOrNull() ?: return null
        return subject to chapter
    }

    fun recommendedTopics(
        classLevel: ClassLevel,
        group: AcademicGroup,
        completedChapterIds: Set<String> = emptySet(),
        recentSubjectIds: List<String> = emptyList(),
        limit: Int = 5
    ): List<RecommendedTopicItem> {
        return CurriculumSyllabusSupplement.recommendedTopicsFor(
            subjects = subjectsFor(classLevel, group),
            classLevel = classLevel,
            completedChapterIds = completedChapterIds,
            recentSubjectIds = recentSubjectIds,
            limit = limit
        )
    }

    fun nextTopicSuggestion(
        subjectId: String?,
        currentChapterTitle: String?,
        classLevel: ClassLevel,
        group: AcademicGroup,
        completedChapterIds: Set<String> = emptySet()
    ): RecommendedTopicItem? {
        return CurriculumSyllabusSupplement.nextRecommendedChapter(
            subjectId = subjectId,
            currentChapterTitle = currentChapterTitle,
            classLevel = classLevel,
            academicGroup = group,
            completedChapterIds = completedChapterIds
        )
    }
}
