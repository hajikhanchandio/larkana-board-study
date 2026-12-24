package com.example.data.curriculum

import com.example.data.model.AcademicGroup
import com.example.data.model.ClassLevel
import com.example.data.model.TextbookMedium
import com.example.data.model.TextbookResource

/**
 * Verified catalog of all 56 Class 9–12 textbooks listed on the official Sindh Textbook Board
 * eBooks Portal (https://portal.stbb.edu.pk/ebooks/ / https://ebooks.stbb.edu.pk/).
 *
 * Counts directly verified against live portal pagination:
 * - Class IX (class.php?id=10, pages 1–2): 23 books
 * - Class X  (class.php?id=11):            16 books
 * - Class XI (class.php?id=14):             9 books
 * - Class XII (class.php?id=15):            8 books
 *
 * Download links on STBB's portal use expiring session-bound signed tokens (`pdf_proxy.php`),
 * so every book stores its permanent official `book.php?id=<ID>` page URL and fetches a fresh
 * verified PDF link on demand via [com.example.data.textbook.StbbPortalRepository].
 */
object StbbOfficialCatalog {

    private const val ORIGIN = "https://ebooks.stbb.edu.pk"

    val stbbClassIdMap: Map<ClassLevel, Int> = mapOf(
        ClassLevel.CLASS_9 to 10,
        ClassLevel.CLASS_10 to 11,
        ClassLevel.CLASS_11 to 14,
        ClassLevel.CLASS_12 to 15
    )

    private fun book(
        stbbId: Int,
        classLevel: ClassLevel,
        subjectName: String,
        title: String,
        medium: TextbookMedium,
        coverFile: String,
        groups: Set<AcademicGroup>,
        note: String = ""
    ): TextbookResource {
        val codePrefix = subjectName.uppercase().filter { it.isLetter() }.take(3).ifBlank { "STB" }
        val medCode = when (medium) {
            TextbookMedium.ENGLISH -> "EN"
            TextbookMedium.URDU -> "UR"
            TextbookMedium.SINDHI -> "SD"
        }
        val subjectId = "${codePrefix.lowercase()}_${classLevel.code}"
        val matchedChapters = CurriculumCatalog.allSubjects
            .firstOrNull {
                it.classLevel == classLevel &&
                    (it.name.equals(subjectName, ignoreCase = true) ||
                        (subjectName == "Mathematics" && it.name.contains("Math", ignoreCase = true)) ||
                        (subjectName == "Islamiyat" && it.name.contains("Islam", ignoreCase = true)))
            }?.chapters?.size ?: 0
        return TextbookResource(
            id = "stbb_$stbbId",
            subjectId = subjectId,
            title = title,
            textbookCode = "STBB-$codePrefix-${classLevel.code}-$medCode-$stbbId",
            classLevel = classLevel,
            applicableGroups = groups,
            medium = medium,
            chaptersCount = matchedChapters,
            officialPortalUrl = "$ORIGIN/book.php?id=$stbbId",
            sourceAttribution = "Official STBB eBooks Portal (ID #$stbbId)",
            stbbBookId = stbbId,
            subjectName = subjectName,
            coverUrl = "$ORIGIN/uploads/books_images/$coverFile",
            isPdfAvailable = true,
            availabilityNote = note
        )
    }

    private val ALL_GROUPS: Set<AcademicGroup> = AcademicGroup.entries.toSet()
    private val BIO_GROUPS: Set<AcademicGroup> = setOf(AcademicGroup.SCIENCE_BIO, AcademicGroup.PRE_MEDICAL)
    private val CS_GROUPS: Set<AcademicGroup> = setOf(AcademicGroup.SCIENCE_CS, AcademicGroup.ICS)
    private val MATH_HSC_GROUPS: Set<AcademicGroup> = setOf(AcademicGroup.PRE_ENGINEERING, AcademicGroup.ICS)
    private val SCIENCE_HSC_GROUPS: Set<AcademicGroup> = setOf(
        AcademicGroup.PRE_MEDICAL,
        AcademicGroup.PRE_ENGINEERING,
        AcademicGroup.ICS
    )
    private val SSC_GROUPS: Set<AcademicGroup> = setOf(AcademicGroup.SCIENCE_BIO, AcademicGroup.SCIENCE_CS)

    val allVerifiedBooks: List<TextbookResource> = listOf(
        // ── CLASS IX (23 official books, class.php?id=10 pages 1–2) ──
        book(117, ClassLevel.CLASS_9, "Biology", "Biology IX", TextbookMedium.ENGLISH, "2069794387.jpg?v=1597845203", BIO_GROUPS),
        book(118, ClassLevel.CLASS_9, "Biology", "Biology IX", TextbookMedium.URDU, "1746890541.JPG?v=1597846701", BIO_GROUPS),
        book(119, ClassLevel.CLASS_9, "Biology", "Biology IX", TextbookMedium.SINDHI, "1161859518.JPG?v=1597847035", BIO_GROUPS),

        book(195, ClassLevel.CLASS_9, "Chemistry", "Chemistry IX", TextbookMedium.ENGLISH, "1620749291.JPG?v=1663609887", SSC_GROUPS),
        book(197, ClassLevel.CLASS_9, "Chemistry", "Chemistry IX", TextbookMedium.URDU, "cover_69c39742cbe53.png?v=1774433591", SSC_GROUPS),
        book(196, ClassLevel.CLASS_9, "Chemistry", "Chemistry IX", TextbookMedium.SINDHI, "1430154326.JPG?v=1663609438", SSC_GROUPS),

        book(121, ClassLevel.CLASS_9, "Computer Science", "Computer Science IX", TextbookMedium.ENGLISH, "1441448209.JPG?v=1597848411", CS_GROUPS),
        book(291, ClassLevel.CLASS_9, "Computer Science", "Computer Science IX", TextbookMedium.URDU, "151101432.jpg?v=1747333946", CS_GROUPS),
        book(184, ClassLevel.CLASS_9, "Computer Science", "Computer Science IX", TextbookMedium.SINDHI, "1724460368.JPG?v=1630503005", CS_GROUPS),

        book(147, ClassLevel.CLASS_9, "English", "My English IX", TextbookMedium.ENGLISH, "868750678.PNG?v=1797242589", ALL_GROUPS),

        book(267, ClassLevel.CLASS_9, "Islamiyat", "Islamiyat IX-X", TextbookMedium.ENGLISH, "1129776401.png?v=1697131956", ALL_GROUPS, "Combined IX–X edition • English medium"),
        book(265, ClassLevel.CLASS_9, "Islamiyat", "Islamiyat IX - X", TextbookMedium.URDU, "663757253.png?v=1697126383", ALL_GROUPS, "Combined IX–X edition • Urdu medium"),
        book(264, ClassLevel.CLASS_9, "Islamiyat", "Islamiyat X - IX", TextbookMedium.SINDHI, "2068487361.png?v=1697125197", ALL_GROUPS, "Combined IX–X edition • Sindhi medium"),

        book(180, ClassLevel.CLASS_9, "Mathematics", "Math IX", TextbookMedium.ENGLISH, "1452784081.png?v=1797592175", SSC_GROUPS),
        book(148, ClassLevel.CLASS_9, "Mathematics", "Riazi IX", TextbookMedium.URDU, "504304260.png?v=1733230614", SSC_GROUPS),
        book(275, ClassLevel.CLASS_9, "Mathematics", "Riazi IX", TextbookMedium.SINDHI, "1670965836.png?v=1716560952", SSC_GROUPS),

        book(183, ClassLevel.CLASS_9, "Pakistan Studies", "Pakistan Studies IX", TextbookMedium.URDU, "501649783.JPG?v=1692978647", ALL_GROUPS),
        book(174, ClassLevel.CLASS_9, "Physics", "Physics IX", TextbookMedium.ENGLISH, "622975132.jpg?v=1796212760", SSC_GROUPS),
        book(247, ClassLevel.CLASS_9, "Religious Studies", "Religious Studies IX -X", TextbookMedium.ENGLISH, "70559981.png?v=1696941155", ALL_GROUPS, "Combined IX–X • For non-Muslim students"),

        book(212, ClassLevel.CLASS_9, "Sindhi", "Asaan Sindhi IX - X", TextbookMedium.URDU, "cover_69b06f2d69dd4.jpg?v=1773222649", ALL_GROUPS, "Combined IX–X • Sindhi course for Urdu-medium students"),
        book(211, ClassLevel.CLASS_9, "Sindhi", "Sindhi Lazmi IX - X", TextbookMedium.SINDHI, "1621637426.png?v=1773313774", ALL_GROUPS, "Combined IX–X compulsory edition • Sindhi medium"),

        book(13, ClassLevel.CLASS_9, "Urdu", "Asan Urdu IX - X", TextbookMedium.URDU, "1667955905.jpg?v=1597146667", ALL_GROUPS, "Combined IX–X edition • Easy Urdu course"),
        book(22, ClassLevel.CLASS_9, "Urdu", "Urdu lazmi IX - X", TextbookMedium.URDU, "30246203.jpg?v=1594484170", ALL_GROUPS, "Combined IX–X compulsory edition • Urdu medium"),

        // ── CLASS X (16 official books, class.php?id=11) ──
        book(188, ClassLevel.CLASS_10, "Biology", "Biology X", TextbookMedium.ENGLISH, "1012741228.JPG?v=1630512306", BIO_GROUPS),
        book(186, ClassLevel.CLASS_10, "Biology", "Biology X", TextbookMedium.SINDHI, "671322039.JPG?v=1630509042", BIO_GROUPS),

        book(198, ClassLevel.CLASS_10, "Chemistry", "Chemistry X", TextbookMedium.ENGLISH, "797934480.JPG?v=1663942974", SSC_GROUPS),
        book(200, ClassLevel.CLASS_10, "Chemistry", "Chemistry X", TextbookMedium.URDU, "cover_69c39a489dbcb.png?v=1774433581", SSC_GROUPS),
        book(199, ClassLevel.CLASS_10, "Chemistry", "Chemistry X", TextbookMedium.SINDHI, "1163133280.JPG?v=1663950616", SSC_GROUPS),

        book(204, ClassLevel.CLASS_10, "Computer Science", "Computer Science X", TextbookMedium.ENGLISH, "cover_69d6bfaa56ea7.jpg?v=1775688650", CS_GROUPS),
        book(201, ClassLevel.CLASS_10, "English", "Secondary Stage English X", TextbookMedium.ENGLISH, "1739674047.PNG?v=1797242596", ALL_GROUPS),

        book(205, ClassLevel.CLASS_10, "Mathematics", "Math X", TextbookMedium.ENGLISH, "530438481.png?v=1797592133", SSC_GROUPS),
        book(277, ClassLevel.CLASS_10, "Mathematics", "Riazi Urdu X", TextbookMedium.URDU, "997723926.png?v=1717094043", SSC_GROUPS),
        book(285, ClassLevel.CLASS_10, "Mathematics", "Riazi X", TextbookMedium.SINDHI, "1514411626.png?v=1735835364", SSC_GROUPS),

        book(235, ClassLevel.CLASS_10, "Pakistan Studies", "Pak Studies X", TextbookMedium.ENGLISH, "765309191.png?v=1696520012", ALL_GROUPS),
        book(227, ClassLevel.CLASS_10, "Pakistan Studies", "Mutala E Pakistan", TextbookMedium.URDU, "1916365777.png?v=1693233649", ALL_GROUPS),

        book(202, ClassLevel.CLASS_10, "Physics", "Physics X", TextbookMedium.ENGLISH, "575393607.JPG?v=1797586067", SSC_GROUPS),
        book(223, ClassLevel.CLASS_10, "Physics", "Physics X", TextbookMedium.SINDHI, "924203581.PNG?v=1797591711", SSC_GROUPS),

        book(252, ClassLevel.CLASS_10, "Religious Studies", "Mazhabi Taleemat IX - X", TextbookMedium.SINDHI, "1738482689.png?v=1696947415", ALL_GROUPS, "Combined IX–X • For non-Muslim students (Sindhi)"),
        book(316, ClassLevel.CLASS_10, "Sindhi", "Asan Sindhi IX-X", TextbookMedium.URDU, "cover_69aab648d6239.jpg?v=1772799070", ALL_GROUPS, "Combined IX–X • Sindhi course for Urdu-medium students"),

        // ── CLASS XI (9 official books, class.php?id=14) ──
        book(219, ClassLevel.CLASS_11, "Biology", "Biology XI", TextbookMedium.ENGLISH, "1906338761.PNG?v=1693013833", setOf(AcademicGroup.PRE_MEDICAL)),
        book(206, ClassLevel.CLASS_11, "Chemistry", "Chemistry XI", TextbookMedium.ENGLISH, "508055262.JPG?v=1797249099", SCIENCE_HSC_GROUPS),
        book(324, ClassLevel.CLASS_11, "Computer Science", "Computer Science XI", TextbookMedium.ENGLISH, "cover_6aaa574eb6000.png?v=1789555605", setOf(AcademicGroup.ICS)),
        book(203, ClassLevel.CLASS_11, "English", "English XI", TextbookMedium.ENGLISH, "2032304972.JPG?v=1797242599", ALL_GROUPS),
        book(214, ClassLevel.CLASS_11, "Urdu", "Gulzar-E-Urdu XI", TextbookMedium.URDU, "608225154.png?v=1692980556", ALL_GROUPS),
        book(266, ClassLevel.CLASS_11, "Islamiyat", "Islamiyat XI- XII", TextbookMedium.SINDHI, "234995630.png?v=1697127327", ALL_GROUPS, "Combined XI–XII edition • Sindhi medium"),
        book(207, ClassLevel.CLASS_11, "Mathematics", "Math XI", TextbookMedium.ENGLISH, "17724355.png?v=1797592164", MATH_HSC_GROUPS),
        book(221, ClassLevel.CLASS_11, "Physics", "Physics XI", TextbookMedium.ENGLISH, "1502217710.PNG?v=1797591703", SCIENCE_HSC_GROUPS),
        book(323, ClassLevel.CLASS_11, "Urdu", "Salees Urdu", TextbookMedium.SINDHI, "cover_69c4eb8998814.png?v=1775649482", ALL_GROUPS, "Urdu course for Sindhi-medium students"),

        // ── CLASS XII (8 official books, class.php?id=15) ──
        book(228, ClassLevel.CLASS_12, "Biology", "Biology XII", TextbookMedium.ENGLISH, "319808494.png?v=1695131685", setOf(AcademicGroup.PRE_MEDICAL)),
        book(218, ClassLevel.CLASS_12, "Chemistry", "Chemistry XII", TextbookMedium.ENGLISH, "1793776781.png?v=1796214269", SCIENCE_HSC_GROUPS),
        book(327, ClassLevel.CLASS_12, "English", "Comprehensive English Book XII", TextbookMedium.ENGLISH, "cover_6b0fe58f924df.png?v=1796207525", ALL_GROUPS),
        book(326, ClassLevel.CLASS_12, "Computer Science", "Computer Science XII", TextbookMedium.ENGLISH, "cover_6b0d47e1ac3e6.png?v=1796036087", setOf(AcademicGroup.ICS)),
        book(216, ClassLevel.CLASS_12, "Urdu", "Gulzar-E-Urdu XII", TextbookMedium.URDU, "470596573.jpg?v=1692981389", ALL_GROUPS),
        book(225, ClassLevel.CLASS_12, "Mathematics", "Math XII", TextbookMedium.ENGLISH, "476138304.png?v=1797592189", MATH_HSC_GROUPS),
        book(215, ClassLevel.CLASS_12, "Physics", "Physics XII", TextbookMedium.ENGLISH, "2112649985.png?v=1797586042", SCIENCE_HSC_GROUPS),
        book(286, ClassLevel.CLASS_12, "Sindhi", "Sindhi Lazmi XI- XII", TextbookMedium.SINDHI, "361795481.jpg?v=1746726943", ALL_GROUPS, "Combined XI–XII compulsory edition • Sindhi medium")
    )

    private val combinedCrossReferenceIds: Map<ClassLevel, List<Int>> = mapOf(
        ClassLevel.CLASS_9 to listOf(252),
        ClassLevel.CLASS_10 to listOf(267, 265, 264, 211, 22, 13, 247),
        ClassLevel.CLASS_11 to listOf(286),
        ClassLevel.CLASS_12 to listOf(266)
    )

    /**
     * Verified combined IX–X / XI–XII STBB editions listed under an adjacent class on STBB's portal
     * that also apply to [classLevel]. Never duplicates or invents book IDs.
     */
    fun combinedEditionsFor(
        classLevel: ClassLevel,
        sourceBooks: List<TextbookResource> = allVerifiedBooks
    ): List<TextbookResource> {
        val ids = combinedCrossReferenceIds[classLevel].orEmpty().toSet()
        if (ids.isEmpty()) return emptyList()
        val combinedPool = (sourceBooks + allVerifiedBooks).distinctBy { it.stbbBookId ?: it.id }
        return combinedCrossReferenceIds[classLevel]
            .orEmpty()
            .mapNotNull { id -> combinedPool.firstOrNull { it.stbbBookId == id } }
    }

    /**
     * Honest list of standard subjects/editions NOT currently published on STBB's official portal
     * for each class, shown transparently instead of adding fake or broken entries.
     */
    fun unavailableOnPortalNotes(classLevel: ClassLevel): List<String> = when (classLevel) {
        ClassLevel.CLASS_9 -> listOf(
            "Physics IX (Urdu & Sindhi editions) are not currently listed on STBB's portal.",
            "Pakistan Studies IX (English & Sindhi editions) are not currently listed."
        )
        ClassLevel.CLASS_10 -> listOf(
            "Biology X (Urdu), Computer Science X (Urdu & Sindhi), and Physics X (Urdu) are not currently listed separately on STBB's portal.",
            "Islamiyat IX–X (English, Urdu & Sindhi), Urdu Lazmi IX–X, Asan Urdu IX–X, and Sindhi Lazmi IX–X are official combined editions shown in the Combined Editions section below."
        )
        ClassLevel.CLASS_11 -> listOf(
            "STBB currently publishes Class XI Science & English in English medium only.",
            "Islamiyat XI–XII (English & Urdu) are not currently listed on STBB's portal. Sindhi Lazmi XI–XII is linked in the Combined Editions section below."
        )
        ClassLevel.CLASS_12 -> listOf(
            "Pakistan Studies XII (English/Urdu/Sindhi) and separate Urdu/Sindhi editions of Science books are not currently published on STBB's portal.",
            "Islamiyat XI–XII (Sindhi medium) is linked in the Combined Editions section below."
        )
    }
}
