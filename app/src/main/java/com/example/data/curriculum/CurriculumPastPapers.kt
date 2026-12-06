package com.example.data.curriculum

import com.example.data.model.ClassLevel
import com.example.data.model.McqQuestion
import com.example.data.model.PastPaper

object CurriculumPastPapers {

    val pastPapers: List<PastPaper> = listOf(
        PastPaper(
            id = "pp_phy9_2024",
            year = 2024,
            session = "Annual",
            groupShift = "Morning",
            classLevel = ClassLevel.CLASS_9,
            subjectId = "phy_9",
            subjectName = "Physics",
            totalMarks = 75,
            durationMinutes = 180,
            sectionAMcqs = CurriculumMcqsAndTests.mcqsFor(ClassLevel.CLASS_9, "phy_9"),
            sectionBShortQuestions = listOf(
                "Q2. Define Least Count and write the least count of Vernier Callipers and Screw Gauge.",
                "Q3. Derive the first equation of motion (vf = vi + at) using a speed-time graph.",
                "Q4. State Newton's Second Law of Motion and prove F = ma.",
                "Q5. A car of mass 1000 kg accelerates from rest to 20 m/s in 5 s. Find the net force acting on it.",
                "Q6. Define Kinetic Energy and write its formula with SI unit."
            ),
            sectionCLongQuestions = listOf(
                "Q7(a). State and prove the Law of Conservation of Linear Momentum.",
                "Q7(b). Explain construction and working of Micrometer Screw Gauge with zero error correction.",
                "Q8(a). Derive S = vit + ½at² graphically.",
                "Q8(b). Define friction and discuss methods to reduce friction in machines."
            )
        ),
        PastPaper(
            id = "pp_chem9_2023",
            year = 2023,
            session = "Annual",
            groupShift = "Morning",
            classLevel = ClassLevel.CLASS_9,
            subjectId = "chem_9",
            subjectName = "Chemistry",
            totalMarks = 75,
            durationMinutes = 180,
            sectionAMcqs = CurriculumMcqsAndTests.mcqsFor(ClassLevel.CLASS_9, "chem_9"),
            sectionBShortQuestions = listOf(
                "Q2. Differentiate between Empirical Formula and Molecular Formula with examples.",
                "Q3. Calculate the number of moles in 90 g of H₂O.",
                "Q4. Write three postulates of Bohr's Atomic Model.",
                "Q5. Why do ionic compounds have high melting and boiling points?"
            ),
            sectionCLongQuestions = listOf(
                "Q6(a). Describe Rutherford's Alpha Scattering Experiment and its defects.",
                "Q6(b). Explain Ionic and Covalent bonding with dot-and-cross diagrams of NaCl and CH₄."
            )
        ),
        PastPaper(
            id = "pp_phy10_2024",
            year = 2024,
            session = "Annual",
            groupShift = "Evening",
            classLevel = ClassLevel.CLASS_10,
            subjectId = "phy_10",
            subjectName = "Physics",
            totalMarks = 75,
            durationMinutes = 180,
            sectionAMcqs = CurriculumMcqsAndTests.mcqsFor(ClassLevel.CLASS_10, "phy_10"),
            sectionBShortQuestions = listOf(
                "Q2. Define Simple Harmonic Motion and give two daily life examples.",
                "Q3. Find the time period of a simple pendulum of length 1.0 m where g = 9.8 m/s².",
                "Q4. State Ohm's Law and define 1 Ohm resistance.",
                "Q5. Why are domestic electrical appliances connected in parallel?"
            ),
            sectionCLongQuestions = listOf(
                "Q6(a). Prove that the motion of a simple pendulum is SHM and derive T = 2π√(l/g).",
                "Q7(a). Derive the formula for equivalent resistance of three resistors connected in parallel."
            )
        ),
        PastPaper(
            id = "pp_math10_2023",
            year = 2023,
            session = "Annual",
            groupShift = "Morning",
            classLevel = ClassLevel.CLASS_10,
            subjectId = "math_10",
            subjectName = "Mathematics",
            totalMarks = 75,
            durationMinutes = 180,
            sectionAMcqs = CurriculumMcqsAndTests.mcqsFor(ClassLevel.CLASS_10, "math_10"),
            sectionBShortQuestions = listOf(
                "Q2. Find the discriminant of 2x² − 7x + 3 = 0 and state the nature of its roots.",
                "Q3. Form a quadratic equation whose roots are 2 + √3 and 2 − √3.",
                "Q4. Convert 225° into radian measure in terms of π.",
                "Q5. Prove that (1 + tan²θ) cos²θ = 1."
            ),
            sectionCLongQuestions = listOf(
                "Q6. Derive the Quadratic Formula ax² + bx + c = 0 by completing the square.",
                "Q7. Find the angle of elevation of the sun when a 12 m tower casts a 12√3 m shadow."
            )
        ),
        PastPaper(
            id = "pp_phy11_2024",
            year = 2024,
            session = "Annual",
            groupShift = "Morning",
            classLevel = ClassLevel.CLASS_11,
            subjectId = "phy_11",
            subjectName = "Physics",
            totalMarks = 85,
            durationMinutes = 180,
            sectionAMcqs = CurriculumMcqsAndTests.mcqsFor(ClassLevel.CLASS_11, "phy_11"),
            sectionBShortQuestions = listOf(
                "Q2. Show that A·B = B·A and state two physical quantities obtained by scalar product.",
                "Q3. Prove that projectile range is equal for complementary angles θ and (90° − θ).",
                "Q4. Find the angle between vectors A = 2i + 3j − k and B = i − 2j − 4k."
            ),
            sectionCLongQuestions = listOf(
                "Q5. Explain vector addition by rectangular components and find magnitude & direction of resultant.",
                "Q6. Derive expressions for Time of Flight, Maximum Height, and Horizontal Range of a projectile."
            )
        ),
        PastPaper(
            id = "pp_chem11_2023",
            year = 2023,
            session = "Supplementary",
            groupShift = "Morning",
            classLevel = ClassLevel.CLASS_11,
            subjectId = "chem_11",
            subjectName = "Chemistry",
            totalMarks = 85,
            durationMinutes = 180,
            sectionAMcqs = CurriculumMcqsAndTests.mcqsFor(ClassLevel.CLASS_11, "chem_11"),
            sectionBShortQuestions = listOf(
                "Q2. Differentiate between Theoretical Yield and Actual Yield.",
                "Q3. Why is the bond angle in NH₃ 107.5° instead of 109.5°?",
                "Q4. Calculate the bond order of N₂ and O₂ using Molecular Orbital Theory."
            ),
            sectionCLongQuestions = listOf(
                "Q5. Draw the MOT energy level diagram for O₂ molecule and explain its paramagnetic behavior.",
                "Q6. Explain sp³ and sp² hybridization with suitable organic examples."
            )
        ),
        PastPaper(
            id = "pp_phy12_2024",
            year = 2024,
            session = "Annual",
            groupShift = "Morning",
            classLevel = ClassLevel.CLASS_12,
            subjectId = "phy_12",
            subjectName = "Physics",
            totalMarks = 85,
            durationMinutes = 180,
            sectionAMcqs = CurriculumMcqsAndTests.mcqsFor(ClassLevel.CLASS_12, "phy_12"),
            sectionBShortQuestions = listOf(
                "Q2. Why is Cp always greater than Cv for an ideal gas?",
                "Q3. Calculate the efficiency of a Carnot engine operating between 227°C and 27°C.",
                "Q4. Define Threshold Frequency and Stopping Potential in Photoelectric Effect."
            ),
            sectionCLongQuestions = listOf(
                "Q5. Explain the four strokes of a Carnot Cycle with P-V diagram and derive efficiency η = 1 − T₂/T₁.",
                "Q6. Describe the Photoelectric Effect and derive Einstein's Photoelectric Equation."
            )
        ),
        PastPaper(
            id = "pp_math12_2024",
            year = 2024,
            session = "Annual",
            groupShift = "Morning",
            classLevel = ClassLevel.CLASS_12,
            subjectId = "math_12",
            subjectName = "Mathematics",
            totalMarks = 100,
            durationMinutes = 180,
            sectionAMcqs = CurriculumMcqsAndTests.mcqsFor(ClassLevel.CLASS_12, "math_12"),
            sectionBShortQuestions = listOf(
                "Q2. Differentiate y = ln(sin x) + e^(2x) with respect to x.",
                "Q3. Find the local maximum and minimum values of f(x) = x³ − 3x + 2.",
                "Q4. Evaluate ∫ x·eˣ dx using integration by parts."
            ),
            sectionCLongQuestions = listOf(
                "Q5. Find the derivative of sin(x) from first principles.",
                "Q6. Evaluate definite integral ∫₀^(π/4) sec²x dx and compute area bounded by y = x² from x=0 to x=2."
            )
        )
    )

    fun papersFor(classLevel: ClassLevel, subjectId: String? = null): List<PastPaper> {
        val byClass = pastPapers.filter { it.classLevel == classLevel }
        return if (subjectId == null) byClass else byClass.filter { it.subjectId == subjectId }
    }
}
