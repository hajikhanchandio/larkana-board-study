package com.example.data.curriculum

import com.example.data.model.AcademicGroup
import com.example.data.model.BoardQuestion
import com.example.data.model.ChapterInfo
import com.example.data.model.ClassLevel
import com.example.data.model.SubjectInfo

data class RecommendedTopicItem(
    val subjectId: String,
    val subjectName: String,
    val chapterId: String,
    val chapterNumber: Int,
    val chapterTitle: String,
    val classLevel: ClassLevel,
    val reason: String
)

object CurriculumSyllabusSupplement {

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

    private val extraChaptersBySubjectId: Map<String, List<ChapterInfo>> by lazy {
        mapOf(
            "phy_9" to listOf(
                ch(
                    id = "phy_9_ch4",
                    num = 4,
                    title = "Turning Effect of Forces & Equilibrium",
                    summary = "Parallel forces, moment of a force (torque), principle of moments, centre of gravity, couple, and states of equilibrium with practical balance diagrams.",
                    weightage = 12,
                    concepts = listOf(
                        "Torque (τ = r × F = F · d) is the turning effect of a force about a pivot; SI unit is N·m.",
                        "Anti-clockwise torque is taken as positive; clockwise torque is taken as negative.",
                        "First condition of equilibrium: ΣF = 0; Second condition: Στ = 0.",
                        "Practical Verification: Balance a metre rule on a wedge using known slotted weights to confirm Στ(clockwise) = Στ(anticlockwise)."
                    ),
                    formulas = listOf(
                        "τ = F · d = r · F · sinθ  [N·m]",
                        "ΣFx = 0, ΣFy = 0, Στ = 0",
                        "Centre of Mass (uniform lamina): Intersection of medians/plumb lines"
                    ),
                    shorts = listOf(
                        BoardQuestion("Define Moment of a Force and write its SI unit.", "The turning effect of a force about a fixed axis is called torque or moment of force (τ = F·d), measured in Newton-metre (N·m)."),
                        BoardQuestion("Why is a door handle fitted near the outer edge?", "To maximize perpendicular distance d from the hinges so a smaller force produces sufficient torque.")
                    ),
                    longs = listOf(
                        "State and verify the Principle of Moments using a metre-rod practical experiment and labeled diagram.",
                        "Explain stable, unstable, and neutral equilibrium with center-of-gravity diagrams."
                    ),
                    tip = "Draw neat pivot-and-lever-arm diagrams showing perpendicular distance d clearly."
                ),
                ch(
                    id = "phy_9_ch5",
                    num = 5,
                    title = "Gravitation & Practical Dimensions",
                    summary = "Newton's Law of Universal Gravitation, mass of Earth, variation of g with altitude, orbital velocity of satellites, and dimensional checks.",
                    weightage = 11,
                    concepts = listOf(
                        "Every two masses attract each other with F = G·m₁m₂ / r², where G = 6.673 × 10⁻¹¹ N·m²/kg².",
                        "Acceleration due to gravity g = GM / R² decreases with altitude h as g_h = GM / (R + h)².",
                        "Dimensions check: [G] = [M⁻¹ L³ T⁻²], [g] = [L T⁻²]."
                    ),
                    formulas = listOf(
                        "F = G · m₁ · m₂ / r²",
                        "ME = g · R² / G ≈ 6.0 × 10²⁴ kg",
                        "v_orb = √(g_h · (R + h))"
                    ),
                    shorts = listOf(
                        BoardQuestion("What happens to gravitational force if distance between two masses is doubled?", "Force becomes one-fourth (F' = F/4) by the inverse-square law."),
                        BoardQuestion("Give the SI unit and dimensions of Universal Gravitational Constant G.", "SI unit: N·m²·kg⁻²; Dimensions: [M⁻¹ L³ T⁻²].")
                    ),
                    longs = listOf(
                        "Derive the formula for Mass of Earth using Newton's Law of Gravitation.",
                        "Solve numericals on orbital speed of artificial satellites at height h."
                    ),
                    tip = "Remember to add Earth's radius R = 6.4 × 10⁶ m to altitude h before squaring (R + h)."
                )
            ),
            "chem_9" to listOf(
                ch(
                    id = "chem_9_ch5",
                    num = 5,
                    title = "Physical States of Matter & Gas Laws",
                    summary = "Diffusion, effusion, Boyle's Law, Charles's Law, absolute zero (-273.15°C), vapour pressure, boiling point, and crystalline solids.",
                    weightage = 13,
                    concepts = listOf(
                        "Boyle's Law (constant T): P₁V₁ = P₂V₂ (volume inversely proportional to pressure).",
                        "Charles's Law (constant P): V₁/T₁ = V₂/T₂ (Kelvin temperature mandatory).",
                        "Boiling occurs when vapour pressure equals external atmospheric pressure."
                    ),
                    formulas = listOf(
                        "P₁V₁ = P₂V₂  (Boyle's Law)",
                        "V₁ / T₁ = V₂ / T₂  (Charles's Law, T in Kelvin)",
                        "T(K) = t(°C) + 273"
                    ),
                    shorts = listOf(
                        BoardQuestion("Why does water boil at a lower temperature on Mount Everest?", "Atmospheric pressure decreases at high altitude, so water's vapour pressure reaches atmospheric pressure at a lower temperature (~70°C)."),
                        BoardQuestion("Convert 27°C to Kelvin.", "27 + 273 = 300 K.")
                    ),
                    longs = listOf(
                        "State and verify Boyle's Law and Charles's Law with P-V and V-T graphs and numericals.",
                        "Distinguish between amorphous and crystalline solids with examples."
                    ),
                    tip = "Always convert Celsius temperatures to Kelvin before substituting in gas-law numericals."
                ),
                ch(
                    id = "chem_9_ch6",
                    num = 6,
                    title = "Solutions & Electrochemistry",
                    summary = "Molarity, dilution, saturated vs supersaturated solutions, oxidation-reduction rules, electrolysis, and Daniell/Dry cells.",
                    weightage = 14,
                    concepts = listOf(
                        "Molarity (M) = moles of solute / volume of solution in dm³ (Litres).",
                        "Oxidation is loss of electrons (OIL); Reduction is gain of electrons (RIG).",
                        "During electrolysis, cations migrate to Cathode (reduction) and anions migrate to Anode (oxidation)."
                    ),
                    formulas = listOf(
                        "M = (Mass of solute / Molar mass) × (1000 / Volume in cm³)",
                        "M₁V₁ = M₂V₂  (Dilution Formula)",
                        "Zn(s) + Cu²⁺(aq) → Zn²⁺(aq) + Cu(s)"
                    ),
                    shorts = listOf(
                        BoardQuestion("Find molarity of a solution containing 4 g NaOH in 500 cm³ solution (Molar mass NaOH = 40).", "Moles = 4/40 = 0.1 mol; Volume = 0.5 dm³; M = 0.1 / 0.5 = 0.2 M."),
                        BoardQuestion("What is electroplating?", "Depositing a thin protective/decorative layer of a metal onto another object by electrolysis.")
                    ),
                    longs = listOf(
                        "Describe the construction and working of a Galvanic (Daniell) Cell with half-cell reactions.",
                        "Solve numericals on Molarity and Dilution (M₁V₁ = M₂V₂)."
                    ),
                    tip = "Balance charges and atoms in half-reactions at anode and cathode clearly."
                )
            ),
            "bio_9" to listOf(
                ch(
                    id = "bio_9_ch6",
                    num = 6,
                    title = "Enzymes & Bioenergetics",
                    summary = "Mechanism of enzyme action, factors affecting enzyme rate, ATP energy currency, photosynthesis (light & Calvin cycles), and aerobic/anaerobic respiration.",
                    weightage = 15,
                    concepts = listOf(
                        "Enzymes are biological catalysts (mostly globular proteins) that lower activation energy.",
                        "Photosynthesis: 6CO₂ + 6H₂O —(Light, Chlorophyll)→ C₆H₁₂O₆ + 6O₂.",
                        "Aerobic respiration yields ~36–38 ATP per glucose; anaerobic lactic/alcoholic fermentation yields 2 ATP."
                    ),
                    formulas = listOf(
                        "6CO₂ + 6H₂O → C₆H₁₂O₆ + 6O₂  [Photosynthesis]",
                        "C₆H₁₂O₆ + 6O₂ → 6CO₂ + 6H₂O + Energy (ATP)  [Respiration]"
                    ),
                    shorts = listOf(
                        BoardQuestion("Why is ATP called the energy currency of the cell?", "ATP stores chemical energy in high-energy phosphate bonds and releases ~7.3 kcal/mol instantly upon hydrolysis to ADP + Pi."),
                        BoardQuestion("Differentiate between Light and Dark (Calvin) reactions.", "Light reactions occur in thylakoid membranes producing ATP and NADPH; Calvin cycle occurs in stroma fixing CO₂ into glucose.")
                    ),
                    longs = listOf(
                        "Draw and explain the steps of Photosynthesis (Light Reaction & Calvin Cycle).",
                        "Compare Aerobic and Anaerobic Respiration with chemical equations."
                    ),
                    tip = "Draw a neat chloroplast flow diagram showing thylakoids (ATP, NADPH) feeding the stroma (Calvin Cycle)."
                )
            ),
            "math_9" to listOf(
                ch(
                    id = "math_9_ch3",
                    num = 3,
                    title = "Algebraic Expressions, Factorization & Linear Equations",
                    summary = "Algebraic identities, surds, factorization by grouping & remainder theorem, linear equations, and inequalities in one variable.",
                    weightage = 16,
                    concepts = listOf(
                        "Remainder Theorem: When polynomial P(x) is divided by (x − a), the remainder is P(a).",
                        "Factor Theorem: (x − a) is a factor of P(x) if and only if P(a) = 0.",
                        "Quadratic algebraic identities speed up factorization and numerical evaluation."
                    ),
                    formulas = listOf(
                        "(a ± b)² = a² ± 2ab + b²",
                        "a³ ± b³ = (a ± b)(a² ∓ ab + b²)",
                        "(a + b + c)² = a² + b² + c² + 2(ab + bc + ca)"
                    ),
                    shorts = listOf(
                        BoardQuestion("Factorize x³ − 27.", "x³ − 3³ = (x − 3)(x² + 3x + 9)."),
                        BoardQuestion("Use Remainder Theorem to find remainder when x² − 5x + 8 is divided by (x − 2).", "P(2) = 4 − 10 + 8 = 2.")
                    ),
                    longs = listOf(
                        "Factorize cubic polynomials using Factor Theorem and synthetic division.",
                        "Solve absolute-value linear equations |ax + b| = c and verify solutions."
                    ),
                    tip = "Always substitute extraneous roots back into radical or absolute-value equations to verify validity."
                ),
                ch(
                    id = "math_9_ch9",
                    num = 9,
                    title = "Coordinate Geometry & Geometry Theorems",
                    summary = "Cartesian plane, distance formula, midpoint formula, collinearity, and BISE compulsory congruent-triangle & parallelogram theorems.",
                    weightage = 16,
                    concepts = listOf(
                        "Distance between P(x₁, y₁) and Q(x₂, y₂): d = √((x₂ − x₁)² + (y₂ − y₁)²).",
                        "Three points A, B, C are collinear if AB + BC = AC.",
                        "Opposite sides and opposite angles of a parallelogram are congruent, and diagonals bisect each other."
                    ),
                    formulas = listOf(
                        "d = √((x₂ − x₁)² + (y₂ − y₁)²)",
                        "M = ((x₁ + x₂)/2 , (y₁ + y₂)/2)"
                    ),
                    shorts = listOf(
                        BoardQuestion("Find distance between (1, 2) and (4, 6).", "d = √((4−1)² + (6−2)²) = √(9 + 16) = √25 = 5 units."),
                        BoardQuestion("Find midpoint of (−2, 5) and (6, 3).", "M = ((−2+6)/2, (5+3)/2) = (2, 4).")
                    ),
                    longs = listOf(
                        "Prove: If two sides of a triangle are congruent, the angles opposite to them are congruent.",
                        "Verify whether three given vertices form a right-angled or isosceles triangle using distance formula."
                    ),
                    tip = "In Geometry Theorems, write Given, To Prove, Construction, and Statement-Reason columns neatly."
                )
            ),
            "eng_9" to listOf(
                ch(
                    id = "eng_9_ch3",
                    num = 3,
                    title = "Grammar, Tenses, Active/Passive & Composition",
                    summary = "All 12 English tenses, active-to-passive transformations, direct/indirect speech, formal letters, applications, and unseen comprehension.",
                    weightage = 22,
                    concepts = listOf(
                        "Passive structure uses 'be + past participle (V3)' matching the active verb tense.",
                        "In indirect speech, present tense reporting verbs become corresponding past forms when reporting verb is in past.",
                        "Formal applications follow Sender/Principal address, Salutation, Subject, Body, and Yours obediently."
                    ),
                    formulas = listOf(
                        "Active: Subject + V1/V2 + Object  ⇒  Passive: Object + is/was + V3 + by Subject"
                    ),
                    shorts = listOf(
                        BoardQuestion("Change into Passive Voice: 'Ali writes a letter.'", "A letter is written by Ali."),
                        BoardQuestion("Change into Indirect Speech: He said, 'I am studying Physics.'", "He said that he was studying Physics.")
                    ),
                    longs = listOf(
                        "Write a formal letter to the Editor regarding street cleanliness or load-shedding in Larkana.",
                        "Write a well-structured essay on 'Importance of Education' or 'A Rainy Day'."
                    ),
                    tip = "Double-check subject-verb agreement and third-form participles (written, taken, broken) in Voice questions."
                )
            ),
            "phy_10" to listOf(
                ch(
                    id = "phy_10_ch12",
                    num = 12,
                    title = "Geometrical Optics & Optical Instruments",
                    summary = "Reflection, spherical mirrors, Snell's law of refraction, total internal reflection, convex/concave lenses, ray diagrams, and human eye defects.",
                    weightage = 15,
                    concepts = listOf(
                        "Snell's Law: n = sin(i) / sin(r).",
                        "Total Internal Reflection occurs when light travels from denser to rarer medium with angle i > critical angle C.",
                        "Myopia (near-sightedness) is corrected by Concave lens; Hypermetropia (far-sightedness) by Convex lens."
                    ),
                    formulas = listOf(
                        "1/f = 1/p + 1/q  (Mirror & Lens Equation)",
                        "M = hi/ho = q/p",
                        "n = 1 / sin(C)",
                        "P = 1 / f(m)  [Dioptre]"
                    ),
                    shorts = listOf(
                        BoardQuestion("State two conditions for Total Internal Reflection.", "1. Light must travel from optically denser to rarer medium. 2. Angle of incidence must exceed critical angle."),
                        BoardQuestion("Find power of a convex lens of focal length 25 cm.", "f = 0.25 m ⇒ P = 1 / 0.25 = +4 D.")
                    ),
                    longs = listOf(
                        "Draw neat ray diagrams for image formation by a Convex Lens for different object positions.",
                        "Explain Compound Microscope or Astronomical Telescope with ray diagram and magnifying power."
                    ),
                    tip = "Sign convention: f is positive for convex lens/concave mirror, negative for concave lens/convex mirror."
                ),
                ch(
                    id = "phy_10_ch15",
                    num = 15,
                    title = "Electromagnetism, Logic & Nuclear Physics",
                    summary = "Magnetic force on conductor, Faraday's induction, transformers, cathode ray oscilloscope (CRO), logic gates, isotopes, and half-life.",
                    weightage = 16,
                    concepts = listOf(
                        "Transformers work on mutual induction for AC only: Vs/Vp = Ns/Np.",
                        "Step-up transformer has Ns > Np; Step-down has Ns < Np.",
                        "Alpha emission reduces A by 4 and Z by 2; Beta⁻ increases Z by 1 with A unchanged."
                    ),
                    formulas = listOf(
                        "Vs / Vp = Ns / Np",
                        "Ip · Vp = Is · Vs  (Ideal Transformer)",
                        "N = N₀ · (½)ⁿ  where n = t / T₁/₂"
                    ),
                    shorts = listOf(
                        BoardQuestion("Why does a transformer not work on DC?", "Direct current produces a constant magnetic flux (ΔΦ = 0), so no EMF is induced in the secondary coil."),
                        BoardQuestion("After 3 half-lives, what fraction of a radioactive sample remains?", "(1/2)³ = 1/8 (or 12.5%) of the original sample.")
                    ),
                    longs = listOf(
                        "Describe construction and working of an AC Transformer and power transmission losses.",
                        "Compare Alpha, Beta, and Gamma radiations in charge, mass, ionization, and penetration."
                    ),
                    tip = "Always verify Vs/Vp = Ns/Np ratio before computing secondary current."
                )
            ),
            "chem_10" to listOf(
                ch(
                    id = "chem_10_ch11",
                    num = 11,
                    title = "Hydrocarbons & Organic Chemistry",
                    summary = "Functional groups, homologous series, IUPAC naming, alkanes, alkenes, alkynes, substitution vs addition reactions, and polymer uses.",
                    weightage = 16,
                    concepts = listOf(
                        "Alkanes (CnH₂n+₂) undergo substitution; Alkenes (CnH₂n) & Alkynes (CnH₂n-₂) undergo addition reactions.",
                        "Decolorization of bromine water distinguishes unsaturated alkenes/alkynes from saturated alkanes.",
                        "Functional groups determine chemical reactivity (–OH alcohols, –COOH carboxylic acids, –CHO aldehydes)."
                    ),
                    formulas = listOf(
                        "CH₄ + Cl₂ —(hν)→ CH₃Cl + HCl",
                        "C₂H₄ + H₂ —(Ni, 250°C)→ C₂H₆",
                        "CaC₂ + 2H₂O → C₂H₂ + Ca(OH)₂"
                    ),
                    shorts = listOf(
                        BoardQuestion("How do you test unsaturation in Ethene chemically?", "Pass the gas through reddish-brown bromine water; ethene decolorizes it immediately."),
                        BoardQuestion("Write general formulas of Alkanes, Alkenes, and Alkynes.", "Alkanes: CnH₂n+₂; Alkenes: CnH₂n; Alkynes: CnH₂n-₂.")
                    ),
                    longs = listOf(
                        "Explain preparation and chemical reactions of Methane and Ethene with balanced equations.",
                        "Define Homologous Series and list five characteristic properties."
                    ),
                    tip = "Balance every organic reaction and label reagents clearly."
                )
            ),
            "bio_10" to listOf(
                ch(
                    id = "bio_10_ch14",
                    num = 14,
                    title = "Coordination, Inheritance & Biotechnology",
                    summary = "Human brain & reflex arc, endocrine hormones, Mendel's laws of segregation & independent assortment, Punnett squares, and recombinant DNA.",
                    weightage = 18,
                    concepts = listOf(
                        "Neuron transmits nerve impulses; Reflex arc coordinates rapid involuntary responses via spinal cord.",
                        "Insulin lowers blood glucose; Glucagon raises blood glucose.",
                        "Mendel's Monohybrid phenotypic ratio is 3:1 (genotypic 1:2:1)."
                    ),
                    formulas = listOf(
                        "Monohybrid Cross (Tt × Tt) → TT : 2Tt : tt  (Phenotypic 3:1)"
                    ),
                    shorts = listOf(
                        BoardQuestion("State Mendel's Law of Segregation.", "The two alleles of a gene pair separate cleanly during gamete formation so each gamete receives only one allele."),
                        BoardQuestion("Name two functions of Insulin.", "Promotes glucose uptake by body cells and stimulates glycogenesis (glucose → glycogen) in the liver.")
                    ),
                    longs = listOf(
                        "Explain the structure of Human Brain (Forebrain, Midbrain, Hindbrain) and Neuron with diagram.",
                        "State and prove Mendel's Law of Independent Assortment using a checkerboard."
                    ),
                    tip = "Draw neat Punnett squares and clearly label F₁ and F₂ phenotypes/genotypes."
                )
            ),
            "math_10" to listOf(
                ch(
                    id = "math_10_ch20",
                    num = 20,
                    title = "Variations, Partial Fractions, Sets & Functions",
                    summary = "Direct/inverse variation, k-method proofs, decomposing rational fractions into partial fractions, set operations, and types of functions.",
                    weightage = 16,
                    concepts = listOf(
                        "Componendo-Dividendo Theorem: a/b = c/d ⟹ (a+b)/(a−b) = (c+d)/(c−d).",
                        "Partial fractions split P(x)/Q(x) (degree P < degree Q) by linear and irreducible quadratic factors.",
                        "A function f: A → B is bijective if it is both one-to-one (injective) and onto (surjective)."
                    ),
                    formulas = listOf(
                        "y ∝ x ⇒ y = k·x  ;  y ∝ 1/x ⇒ y = k/x",
                        "A/(x − a) + B/(x − b) = numerator / [(x − a)(x − b)]",
                        "n(A ∪ B) = n(A) + n(B) − n(A ∩ B)"
                    ),
                    shorts = listOf(
                        BoardQuestion("Verify De Morgan's Law formula.", "(A ∪ B)' = A' ∩ B' and (A ∩ B)' = A' ∪ B'."),
                        BoardQuestion("If y varies directly as x and y = 12 when x = 3, find y when x = 7.", "k = 12/3 = 4 ⇒ y = 4 × 7 = 28.")
                    ),
                    longs = listOf(
                        "Resolve rational expressions with repeated linear and quadratic denominators into partial fractions.",
                        "Prove ratio identities using the k-method and Componendo-Dividendo theorem."
                    ),
                    tip = "If numerator degree ≥ denominator degree, always perform polynomial long division before partial fractions!"
                )
            ),
            "phy_11" to listOf(
                ch(
                    id = "phy_11_ch5",
                    num = 5,
                    title = "Rotational & Circular Motion, Waves & Optics",
                    summary = "Angular kinematics, centripetal acceleration, moment of inertia, angular momentum, Doppler effect, stationary waves, and Young's double-slit interference.",
                    weightage = 18,
                    concepts = listOf(
                        "Law of Conservation of Angular Momentum: L = Iω remains constant when net external torque is zero.",
                        "Young's Double Slit fringe spacing: Δy = λL / d.",
                        "Dimensional check: [Torque] = [M L² T⁻²], [Planck constant h] = [M L² T⁻¹]."
                    ),
                    formulas = listOf(
                        "v = r·ω  ;  ac = v²/r = r·ω²",
                        "L = I·ω = m·v·r  [kg·m²/s]",
                        "KE_rot = ½ I·ω²",
                        "Δy = λ·L / d  [Double-Slit Fringe Spacing]"
                    ),
                    shorts = listOf(
                        BoardQuestion("What happens to fringe spacing in Young's Double Slit experiment if green light replaces red light?", "Since λ_green < λ_red and Δy ∝ λ, the fringe spacing decreases."),
                        BoardQuestion("Why does an ice skater spin faster when pulling arms inward?", "Pulling arms decreases moment of inertia I; by L = Iω conservation, angular velocity ω increases.")
                    ),
                    longs = listOf(
                        "Derive expression for fringe spacing Δy in Young's Double Slit Experiment.",
                        "Explain Doppler Effect in sound waves and derive apparent frequency equations."
                    ),
                    tip = "Check sign conventions in Doppler Effect carefully: approaching observer increases pitch."
                )
            ),
            "chem_11" to listOf(
                ch(
                    id = "chem_11_ch4",
                    num = 4,
                    title = "States of Matter: Gases & Kinetic Theory",
                    summary = "Ideal gas equation (PV = nRT), Dalton's law of partial pressures, Graham's law of diffusion, Van der Waals equation for real gases, and vapour pressure.",
                    weightage = 15,
                    concepts = listOf(
                        "Ideal gas constant R = 0.0821 atm·dm³/(mol·K) = 8.314 J/(mol·K).",
                        "Dalton's Law: Total pressure of non-reacting gases equals sum of partial pressures (P_total = P₁ + P₂ + ...).",
                        "Real gases deviate from ideality at high pressure and low temperature due to intermolecular attraction and finite volume."
                    ),
                    formulas = listOf(
                        "P·V = n·R·T",
                        "r₁ / r₂ = √(M₂ / M₁)  [Graham's Law of Diffusion]",
                        "(P + an²/V²)(V − nb) = nRT  [Van der Waals Equation]"
                    ),
                    shorts = listOf(
                        BoardQuestion("At what conditions does a real gas behave almost ideally?", "At high temperature and low pressure, where intermolecular forces and molecular volume become negligible."),
                        BoardQuestion("Calculate root-mean-square diffusion ratio of H₂ (M=2) to O₂ (M=32).", "r(H₂)/r(O₂) = √(32/2) = √16 = 4 : 1.")
                    ),
                    longs = listOf(
                        "Derive the General Gas Equation PV = nRT and calculate R in SI and atm·dm³ units.",
                        "State Kinetic Molecular Theory postulates and explain deviation of real gases using compressibility factor Z."
                    ),
                    tip = "Match units of P (atm vs Pa) and V (dm³ vs m³) carefully before picking R = 0.0821 or 8.314."
                ),
                ch(
                    id = "chem_11_ch6",
                    num = 6,
                    title = "Thermochemistry & Chemical Kinetics",
                    summary = "Enthalpy change (ΔH), Hess's law of constant heat summation, Born-Haber cycle, rate law, order of reaction, Arrhenius activation energy, and catalysis.",
                    weightage = 16,
                    concepts = listOf(
                        "Exothermic reactions release heat (ΔH < 0); Endothermic reactions absorb heat (ΔH > 0).",
                        "Hess's Law: Total enthalpy change is independent of the route taken between initial and final states.",
                        "Rate of reaction doubles roughly for every 10 K rise in temperature."
                    ),
                    formulas = listOf(
                        "ΔH = ΔE + P·ΔV",
                        "Rate = k [A]ᵐ [B]ⁿ",
                        "k = A · e^(−Ea / RT)"
                    ),
                    shorts = listOf(
                        BoardQuestion("State Hess's Law of Constant Heat Summation.", "If a chemical reaction takes place in one step or several steps, the total enthalpy change remains the same."),
                        BoardQuestion("What is the order of a reaction if Rate = k[A]²[B]¹?", "Overall order = 2 + 1 = 3 (Third-order reaction).")
                    ),
                    longs = listOf(
                        "State and explain First Law of Thermodynamics and prove qp = ΔH.",
                        "Define Activation Energy and explain factors affecting Rate of Reaction."
                    ),
                    tip = "Reversing a thermochemical equation reverses the sign of ΔH; multiplying coefficients scales ΔH identically."
                )
            ),
            "bio_11" to listOf(
                ch(
                    id = "bio_11_ch11",
                    num = 11,
                    title = "Bioenergetics, Nutrition & Transport",
                    summary = "Non-cyclic photophosphorylation (Z-scheme), Krebs cycle, electron transport chain, human digestive enzymes, and cardiac cycle / ascent of sap.",
                    weightage = 17,
                    concepts = listOf(
                        "Glycolysis occurs in cytosol producing 2 pyruvate + 2 net ATP + 2 NADH.",
                        "Krebs cycle occurs in mitochondrial matrix producing CO₂, NADH, FADH₂, and GTP/ATP.",
                        "Cohesion-Tension Theory (Dixon & Joly) explains ascent of sap through xylem."
                    ),
                    formulas = listOf(
                        "Total Aerobic ATP Yield ≈ 36–38 ATP per glucose molecule"
                    ),
                    shorts = listOf(
                        BoardQuestion("Name the pacemaker of the human heart.", "Sinoatrial (SA) Node located in the upper right atrium."),
                        BoardQuestion("What are the final electron and proton acceptors in aerobic respiration?", "Oxygen (O₂), forming water (H₂O).")
                    ),
                    longs = listOf(
                        "Describe Z-Scheme (Non-cyclic Photophosphorylation) with labeled flow diagram.",
                        "Explain the Human Cardiac Cycle and ECG waves (P, QRS, T)."
                    ),
                    tip = "Draw neat flowcharts for Glycolysis → Link Reaction → Krebs Cycle → ETC."
                )
            ),
            "math_11" to listOf(
                ch(
                    id = "math_11_ch5",
                    num = 5,
                    title = "Algebra, Binomial Theorem & Trigonometry Identities",
                    summary = "Arithmetic/Geometric progressions, Permutations/Combinations, Mathematical Induction, Binomial expansion, Fundamental & Double-angle Trig identities.",
                    weightage = 18,
                    concepts = listOf(
                        "Sum of infinite Geometric Series (|r| < 1): S∞ = a / (1 − r).",
                        "General term in (a + b)ⁿ: T(r+1) = C(n, r) · aⁿ⁻ʳ · bʳ.",
                        "sin(2θ) = 2 sinθ cosθ ; cos(2θ) = cos²θ − sin²θ = 1 − 2sin²θ."
                    ),
                    formulas = listOf(
                        "an = a₁ + (n − 1)d  ;  Sn = (n/2)[2a₁ + (n − 1)d]",
                        "S∞ = a₁ / (1 − r)  (|r| < 1)",
                        "sin(α ± β) = sinα cosβ ± cosα sinβ",
                        "Law of Cosines: c² = a² + b² − 2ab cosC"
                    ),
                    shorts = listOf(
                        BoardQuestion("Find sum to infinity of 1 + 1/3 + 1/9 + ...", "a = 1, r = 1/3 ⇒ S∞ = 1 / (1 − 1/3) = 3/2."),
                        BoardQuestion("Find the middle term of (x + 2)⁶.", "n = 6 ⇒ T(4) = C(6,3)·x³·2³ = 20 × 8 x³ = 160 x³.")
                    ),
                    longs = listOf(
                        "Prove trig identities and solve oblique triangles using Law of Sines & Cosines.",
                        "Prove divisibility/series formulas by Principle of Mathematical Induction."
                    ),
                    tip = "Remember T(r+1) index shift in Binomial Theorem so exponent of b is r, not r+1."
                )
            ),
            "phy_12" to listOf(
                ch(
                    id = "phy_12_ch13",
                    num = 13,
                    title = "Electrostatics, Current & Electromagnetism",
                    summary = "Coulomb's law, Gauss's law, capacitors, Kirchhoff's rules, Wheatstone bridge, Ampere's law, Lorentz force, e/m of electron, and AC circuits.",
                    weightage = 18,
                    concepts = listOf(
                        "Gauss's Law: Electric flux Φ = Q_enclosed / ε₀.",
                        "Kirchhoff's Current Law (ΣI = 0) expresses charge conservation; Voltage Law (ΣV = 0) expresses energy conservation.",
                        "Force on moving charge F = q(v × B) deflects electrons in circular path r = mv/(qB)."
                    ),
                    formulas = listOf(
                        "F = (1 / 4πε₀) · q₁q₂ / r²  ;  E = F / q",
                        "C = ε₀·A / d  ;  U = ½ C·V²",
                        "e / m = 2V / (B² · r²)",
                        "Z = √(R² + (XL − XC)²)  [RLC Series Impedance]"
                    ),
                    shorts = listOf(
                        BoardQuestion("State the principle of a Wheatstone Bridge when balanced.", "When galvanometer shows null deflection (Ig = 0), R₁ / R₂ = R₃ / R₄."),
                        BoardQuestion("Why does a magnetic force do zero work on a moving charge?", "Because F = q(v × B) is always perpendicular to velocity v and displacement.")
                    ),
                    longs = listOf(
                        "State Gauss's Law and apply it to find electric intensity between oppositely charged plates.",
                        "Describe Thomson's experiment to measure charge-to-mass ratio (e/m) of an electron."
                    ),
                    tip = "Always draw the closed Gaussian surface clearly when solving Gauss's Law proofs."
                )
            ),
            "chem_12" to listOf(
                ch(
                    id = "chem_12_ch9",
                    num = 9,
                    title = "Alkyl Halides, Alcohols, Aldehydes & Reaction Mechanisms",
                    summary = "SN1 vs SN2 mechanisms, E1/E2 elimination, Grignard reagents, Lucas test, nucleophilic addition in carbonyls, iodoform & silver mirror tests.",
                    weightage = 18,
                    concepts = listOf(
                        "SN2 is single-step bimolecular inversion favored by primary alkyl halides; SN1 is two-step via carbocation favored by tertiary.",
                        "Tollens' reagent ([Ag(NH₃)₂]⁺) oxidizes aldehydes to silver mirror, distinguishing them from ketones.",
                        "Aldol condensation requires carbonyl compounds containing α-hydrogen."
                    ),
                    formulas = listOf(
                        "R-X + Mg —(dry ether)→ R-Mg-X (Grignard Reagent)",
                        "Rate(SN2) = k[R-X][Nu⁻]  ;  Rate(SN1) = k[R-X]"
                    ),
                    shorts = listOf(
                        BoardQuestion("How do you distinguish Ethanol from Methanol or Acetone?", "Ethanol and Methyl Ketones give yellow CHI₃ (iodoform) precipitate with I₂ + NaOH; Methanol does not."),
                        BoardQuestion("Why does SN2 proceed with Walden inversion?", "Nucleophile attacks from the backside (180° opposite the leaving halide) in a concerted transition state.")
                    ),
                    longs = listOf(
                        "Compare SN1 and SN2 mechanisms with energy profile diagrams and stereochemistry.",
                        "Explain preparation and synthetic applications of Grignard Reagent."
                    ),
                    tip = "Draw curly arrows showing electron-pair movement clearly in SN1/SN2 and Aldol mechanisms."
                )
            ),
            "math_12" to listOf(
                ch(
                    id = "math_12_ch1",
                    num = 1,
                    title = "Functions, Limits & Continuity",
                    summary = "Domain & range, composite and inverse functions, standard trigonometric & exponential limits, sandwich theorem, and continuity conditions.",
                    weightage = 14,
                    concepts = listOf(
                        "lim(x→0) [sin(x)/x] = 1 (when x is in radians).",
                        "lim(n→∞) (1 + 1/n)ⁿ = e ≈ 2.71828.",
                        "A function f(x) is continuous at x = c iff f(c) exists, lim(x→c) f(x) exists, and both are equal."
                    ),
                    formulas = listOf(
                        "lim(θ→0) (sin θ / θ) = 1",
                        "lim(x→0) (aˣ − 1) / x = ln(a)",
                        "lim(x→0) (1 + x)^(1/x) = e"
                    ),
                    shorts = listOf(
                        BoardQuestion("Evaluate lim(x→0) [sin(5x) / (3x)].", "= (5/3) · lim(5x→0) [sin(5x)/(5x)] = 5/3."),
                        BoardQuestion("Check continuity of f(x) = (x² − 4)/(x − 2) at x = 2.", "Undefined at x = 2 unless f(2) = 4 is defined (removable discontinuity).")
                    ),
                    longs = listOf(
                        "Prove the Sandwich Theorem result lim(θ→0) [sin θ / θ] = 1 geometrically.",
                        "Solve composite/inverse function problems and removable discontinuity proofs."
                    ),
                    tip = "Factor and cancel (x − a) or rationalize numerator before plugging in indeterminate 0/0 limits."
                ),
                ch(
                    id = "math_12_ch6",
                    num = 6,
                    title = "Analytic Geometry, Circle & Conic Sections",
                    summary = "Slope, angle between two lines, distance from point to line, equations of circle, tangent/normal, parabola, ellipse, and hyperbola.",
                    weightage = 20,
                    concepts = listOf(
                        "Circle with centre (h, k) and radius r: (x − h)² + (y − k)² = r²; General form x² + y² + 2gx + 2fy + c = 0.",
                        "Parabola eccentricity e = 1; Ellipse e < 1 (c² = a² − b²); Hyperbola e > 1 (c² = a² + b²).",
                        "Condition of tangency for line y = mx + c to circle x² + y² = a² is c² = a²(1 + m²)."
                    ),
                    formulas = listOf(
                        "Circle Centre = (−g, −f),  r = √(g² + f² − c)",
                        "Parabola: y² = 4ax (Focus (a, 0), Directrix x = −a)",
                        "Ellipse: x²/a² + y²/b² = 1  |  Hyperbola: x²/a² − y²/b² = 1"
                    ),
                    shorts = listOf(
                        BoardQuestion("Find centre and radius of x² + y² − 6x + 8y − 11 = 0.", "2g = −6 ⇒ g = −3; 2f = 8 ⇒ f = 4; Centre = (3, −4); r = √(9 + 16 + 11) = 6."),
                        BoardQuestion("Find focus and latus rectum length of y² = 16x.", "4a = 16 ⇒ a = 4; Focus = (4, 0); Latus rectum = 4a = 16.")
                    ),
                    longs = listOf(
                        "Find equation of a circle passing through three non-collinear points.",
                        "Find foci, vertices, eccentricity, and directrices of given Ellipse and Hyperbola equations."
                    ),
                    tip = "Always divide x² and y² coefficients to 1 first before reading (−g, −f) for a circle."
                ),
                ch(
                    id = "math_12_ch7",
                    num = 7,
                    title = "Vectors & Differential Equations",
                    summary = "Vectors in 2D and 3D space, unit vectors, dot (scalar) and cross (vector) products, scalar triple product, work done, torque, and first-order separable differential equations.",
                    weightage = 16,
                    concepts = listOf(
                        "Scalar (Dot) Product: a·b = |a||b| cosθ (zero for perpendicular vectors).",
                        "Vector (Cross) Product: |a × b| = |a||b| sinθ gives parallelogram area; zero for parallel vectors.",
                        "Scalar Triple Product [a b c] = a·(b × c) gives volume of a parallelepiped (zero if coplanar)."
                    ),
                    formulas = listOf(
                        "cosθ = (a·b) / (|a||b|)",
                        "Unit Vector û = u / |u|",
                        "Work W = F · d  |  Torque τ = r × F"
                    ),
                    shorts = listOf(
                        BoardQuestion("Find λ if vectors 2i + λj + k and 4i − 2j − 2k are perpendicular.", "Dot product = 0 ⇒ 2(4) + λ(−2) + 1(−2) = 0 ⇒ 8 − 2λ − 2 = 0 ⇒ λ = 3."),
                        BoardQuestion("Find area of triangle with adjacent sides a and b.", "Area = ½ |a × b|.")
                    ),
                    longs = listOf(
                        "Find volume of tetrahedron/parallelepiped and prove coplanarity using Scalar Triple Product.",
                        "Solve first-order separable differential equations dy/dx = f(x)g(y) with initial conditions."
                    ),
                    tip = "Use the i, j, k 3×3 determinant carefully for cross products and check the middle sign (−j)."
                )
            ),
            "bio_12" to listOf(
                ch(
                    id = "bio_12_ch15",
                    num = 15,
                    title = "Homeostasis, Support & Nerve Coordination",
                    summary = "Nephron osmoregulation, muscle contraction (sliding filament model), action potential propagation, synapse, and endocrine feedback loops.",
                    weightage = 17,
                    concepts = listOf(
                        "Resting membrane potential of neuron is −70 mV maintained by Na⁺/K⁺ pump.",
                        "Sliding filament theory (Huxley): Actin filaments slide inward over myosin using ATP and Ca²⁺.",
                        "Antidiuretic Hormone (ADH) increases water reabsorption in collecting ducts."
                    ),
                    formulas = listOf(
                        "Impulse Propagation: Resting (−70 mV) → Depolarization (+30 mV) → Repolarization"
                    ),
                    shorts = listOf(
                        BoardQuestion("What is a Synaptic Cleft?", "Microscopic gap between axon terminal of presynaptic neuron and dendrite of postsynaptic neuron crossed by neurotransmitters like acetylcholine."),
                        BoardQuestion("Differentiate between Exoskeleton and Endoskeleton.", "Exoskeleton lies outside body (e.g. arthropods chitin); Endoskeleton lies inside body (e.g. human bone & cartilage).")
                    ),
                    longs = listOf(
                        "Explain Sliding Filament Theory of skeletal muscle contraction with diagram.",
                        "Describe generation and transmission of a Nerve Impulse across a synapse."
                    ),
                    tip = "Draw sarcomere Z-lines, A-band, I-band, and H-zone clearly for full credit."
                )
            ),
            "cs_12" to listOf(
                ch(
                    id = "cs_12_ch2",
                    num = 2,
                    title = "C++ Object-Oriented Programming & Control Flow",
                    summary = "Loops, arrays, functions, recursion, classes & objects, constructors, encapsulation, inheritance, and polymorphism in C++.",
                    weightage = 20,
                    concepts = listOf(
                        "Encapsulation bundles data members and member functions inside a class with private/public access specifiers.",
                        "Constructor has the exact same name as class and executes automatically on object creation.",
                        "Inheritance allows derived class to reuse base class properties."
                    ),
                    formulas = listOf(
                        "class Student { private: int marks; public: Student(int m) { marks = m; } };"
                    ),
                    shorts = listOf(
                        BoardQuestion("Differentiate between Function Overloading and Overriding.", "Overloading uses same function name with different parameter lists (compile-time); Overriding redefines base virtual method in derived class (runtime)."),
                        BoardQuestion("What is a Destructor in C++?", "A special member function prefixed with ~ that releases resources when an object goes out of scope.")
                    ),
                    longs = listOf(
                        "Write a C++ program defining a Student class with constructor, input(), and display() methods.",
                        "Explain types of Inheritance in C++ with syntax examples."
                    ),
                    tip = "Trace dry-run loop outputs row-by-row in rough work before writing final output."
                )
            )
        )
    }

    fun enrichSubjects(baseSubjects: List<SubjectInfo>): List<SubjectInfo> {
        return baseSubjects.map { subject ->
            val extras = extraChaptersBySubjectId[subject.id].orEmpty()
            if (extras.isEmpty()) {
                subject
            } else {
                val existingIds = subject.chapters.map { it.id }.toSet()
                val merged = (subject.chapters + extras.filterNot { it.id in existingIds })
                    .sortedBy { it.number }
                subject.copy(chapters = merged)
            }
        }
    }

    fun recommendedTopicsFor(
        subjects: List<SubjectInfo>,
        classLevel: ClassLevel,
        completedChapterIds: Set<String>,
        recentSubjectIds: List<String>,
        limit: Int = 5
    ): List<RecommendedTopicItem> {
        if (subjects.isEmpty()) return emptyList()
        val orderedSubjects = subjects.sortedBy { subject ->
            val recentIdx = recentSubjectIds.indexOf(subject.id)
            if (recentIdx >= 0) recentIdx else 100
        }
        val items = mutableListOf<RecommendedTopicItem>()
        for (subject in orderedSubjects) {
            val nextPending = subject.chapters.firstOrNull { it.id !in completedChapterIds }
                ?: subject.chapters.firstOrNull()
                ?: continue
            val reason = when {
                subject.id in recentSubjectIds && nextPending.id !in completedChapterIds -> "Continue where you left off"
                nextPending.boardWeightagePercent >= 16 -> "High board exam weightage (${nextPending.boardWeightagePercent}%)"
                nextPending.id !in completedChapterIds -> "Next uncompleted STBB chapter"
                else -> "Revision recommended for ${classLevel.title}"
            }
            items.add(
                RecommendedTopicItem(
                    subjectId = subject.id,
                    subjectName = subject.name,
                    chapterId = nextPending.id,
                    chapterNumber = nextPending.number,
                    chapterTitle = nextPending.title,
                    classLevel = classLevel,
                    reason = reason
                )
            )
            if (items.size >= limit) break
        }
        return items
    }

    fun nextRecommendedChapter(
        subjectId: String?,
        currentChapterTitle: String?,
        classLevel: ClassLevel,
        academicGroup: AcademicGroup,
        completedChapterIds: Set<String>
    ): RecommendedTopicItem? {
        val groupSubjects = CurriculumCatalog.subjectsFor(classLevel, academicGroup)
        val subject = subjectId?.let { CurriculumCatalog.findSubject(it) }
            ?: groupSubjects.firstOrNull()
            ?: return null
        val chapters = subject.chapters
        if (chapters.isEmpty()) return null
        val currentIdx = chapters.indexOfFirst {
            !currentChapterTitle.isNullOrBlank() && it.title.equals(currentChapterTitle, ignoreCase = true)
        }
        val nextInSubject = when {
            currentIdx >= 0 && currentIdx + 1 < chapters.size -> chapters[currentIdx + 1]
            else -> chapters.firstOrNull { it.id !in completedChapterIds && !it.title.equals(currentChapterTitle, ignoreCase = true) }
        }
        if (nextInSubject != null) {
            return RecommendedTopicItem(
                subjectId = subject.id,
                subjectName = subject.name,
                chapterId = nextInSubject.id,
                chapterNumber = nextInSubject.number,
                chapterTitle = nextInSubject.title,
                classLevel = classLevel,
                reason = "Next chapter in ${subject.name}"
            )
        }
        val altSubject = groupSubjects.firstOrNull { it.id != subject.id && it.chapters.isNotEmpty() } ?: return null
        val altChap = altSubject.chapters.first()
        return RecommendedTopicItem(
            subjectId = altSubject.id,
            subjectName = altSubject.name,
            chapterId = altChap.id,
            chapterNumber = altChap.number,
            chapterTitle = altChap.title,
            classLevel = classLevel,
            reason = "Explore ${altSubject.name} next"
        )
    }
}
