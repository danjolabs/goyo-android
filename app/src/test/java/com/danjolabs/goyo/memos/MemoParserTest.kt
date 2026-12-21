package com.danjolabs.goyo.memos

import com.danjolabs.goyo.data.model.MemoField
import com.danjolabs.goyo.data.model.MemoField.Group
import com.danjolabs.goyo.data.model.MemoField.Pair
import com.danjolabs.goyo.data.model.MemoLine
import com.danjolabs.goyo.data.model.MemoLine.Check
import com.danjolabs.goyo.data.model.MemoLine.Gap
import com.danjolabs.goyo.data.model.MemoLine.Text
import com.danjolabs.goyo.data.model.MemoParser
import com.danjolabs.goyo.data.MemoStore
import com.danjolabs.goyo.data.model.MemoText
import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec §6.7: inbox or pasted text is parsed once into fields and a description. */
class MemoParserTest {
    private fun parse(s: String) = MemoParser.parse(s)
    private fun fields(s: String) = parse(s).fields
    private fun desc(s: String) = parse(s).description

    @Test fun koreanCanvasSample() {
        val r = parse(MemoStore.KO_INBOX)
        assertEquals(
            listOf(
                Pair("주소", "부산광역시 해운대구"),
                Group("계좌 번호", listOf(Pair("신한은행", "000-000-000000"), Pair("카카오뱅크", "0000-00-0000000"))),
            ),
            r.fields,
        )
        assertEquals(
            listOf(Check("Check the daily limit", true), Check("OTP card in the drawer", false), Gap, Text("기타 등등")),
            r.description,
        )
    }

    @Test fun keyValueBecomesField() {
        assertEquals(listOf(Pair("Bank", "Shinhan")), fields("Bank: Shinhan"))
        assertEquals(emptyList<MemoLine>(), desc("Bank: Shinhan"))
    }

    @Test fun fieldValueKeepsLaterColons() {
        assertEquals(listOf(Pair("Wi-Fi", "pass: a:b")), fields("Wi-Fi: pass: a:b"))
        assertEquals(listOf(Pair("Site", "https://goyo.app")), fields("Site: https://goyo.app"))
    }

    @Test fun spacesAroundLabelAreTrimmed() {
        assertEquals(listOf(Pair("Account", "110-123")), fields("  Account :   110-123  "))
    }

    @Test fun fullWidthColonIsAPair() {
        assertEquals(listOf(Pair("주소", "서울")), fields("주소： 서울"))
    }

    @Test fun colonWithoutSpaceIsText() {
        assertEquals(listOf(Text("Meet at 10:30")), desc("Meet at 10:30"))
        assertEquals(listOf(Text("https://goyo.app")), desc("https://goyo.app"))
        assertEquals(emptyList<MemoField>(), fields("https://goyo.app"))
    }

    @Test fun emptyValueOrLabelIsText() {
        assertEquals(listOf(Text("Ingredients:")), desc("Ingredients:"))
        assertEquals(listOf(Text(": value")), desc(": value"))
    }

    @Test fun overlongLabelIsText() {
        val line = "This is a rather long sentence that happens to go on: and on"
        assertEquals(listOf(Text(line)), desc(line))
    }

    @Test fun bulletedPairIsAField() {
        assertEquals(listOf(Pair("Minji", "tea set"), Pair("Dad", "hiking socks")), fields("- Minji: tea set\n* Dad: hiking socks"))
    }

    @Test fun checkboxes() {
        assertEquals(
            listOf(Check("Charger", false), Check("Passport", true), Check("Adapter", true), Check("Socks", false)),
            desc("- [ ] Charger\n- [x] Passport\n- [X] Adapter\n* [ ] Socks"),
        )
    }

    @Test fun indentedCheckboxIsStillACheckbox() {
        assertEquals(listOf(Check("Charger", false)), desc("    - [ ] Charger"))
    }

    @Test fun checkboxTextWithColonStaysACheckbox() {
        assertEquals(listOf(Check("Call: the bank", false)), desc("- [ ] Call: the bank"))
        assertEquals(emptyList<MemoField>(), fields("- [ ] Call: the bank"))
    }

    @Test fun groupKeepsItsName() {
        assertEquals(
            listOf(Group("Cards", listOf(Pair("Visa", "1234"), Pair("Amex", "5678")))),
            fields("- Cards\n  - Visa: 1234\n  - Amex: 5678"),
        )
    }

    @Test fun groupMembersWithoutBullets() {
        assertEquals(listOf(Group("Cards", listOf(Pair("Visa", "1234")))), fields("- Cards\n    Visa: 1234"))
    }

    @Test fun groupWithTabIndent() {
        assertEquals(listOf(Group("Cards", listOf(Pair("Visa", "1234")))), fields("- Cards\n\t- Visa: 1234"))
    }

    @Test fun groupEndsAtTheFirstLineThatIsNotAnIndentedPair() {
        val r = parse("- Cards\n  - Visa: 1234\n  - note to self\n- Amex: 5678")
        assertEquals(listOf(Group("Cards", listOf(Pair("Visa", "1234"))), Pair("Amex", "5678")), r.fields)
        assertEquals(listOf(Text("- note to self")), r.description)
    }

    @Test fun groupEndsAtABlankLine() {
        val r = parse("- Cards\n  - Visa: 1234\n\n  - Amex: 5678")
        assertEquals(listOf(Group("Cards", listOf(Pair("Visa", "1234"))), Pair("Amex", "5678")), r.fields)
    }

    @Test fun groupEndsAtAnIndentedCheckbox() {
        val r = parse("- Cards\n  - Visa: 1234\n  - [ ] Renew")
        assertEquals(listOf(Group("Cards", listOf(Pair("Visa", "1234")))), r.fields)
        assertEquals(listOf(Check("Renew", false)), r.description)
    }

    @Test fun bulletWithoutIndentedPairsIsText() {
        assertEquals(listOf(Text("- milk"), Text("- eggs")), desc("- milk\n- eggs"))
        assertEquals(emptyList<MemoField>(), fields("- milk\n- eggs"))
    }

    @Test fun bulletFollowedBySameLevelPairIsNotAGroup() {
        val r = parse("- Cards\n- Visa: 1234")
        assertEquals(listOf(Pair("Visa", "1234")), r.fields)
        assertEquals(listOf(Text("- Cards")), r.description)
    }

    @Test fun nestedGroupUnderIndentedBullet() {
        assertEquals(listOf(Group("Cards", listOf(Pair("Visa", "1")))), fields("  - Cards\n      - Visa: 1"))
    }

    @Test fun otherLinesBecomeTextAndBlankLinesGaps() {
        assertEquals(listOf(Text("One"), Gap, Text("Two")), desc("One\n\nTwo"))
    }

    @Test fun consecutiveBlankLinesBecomeOneGap() {
        assertEquals(listOf(Text("One"), Gap, Text("Two")), desc("One\n\n\n   \nTwo"))
    }

    @Test fun gapsAtTheStartAndEndAreDropped() {
        assertEquals(listOf(Text("One")), desc("\n\nOne\n\n"))
    }

    @Test fun gapsLeftByFieldsCollapse() {
        assertEquals(listOf(Text("One"), Gap, Text("Two")), desc("One\n\nk: v\n\nTwo"))
    }

    @Test fun textIsTrimmed() {
        assertEquals(listOf(Text("indented text")), desc("    indented text   "))
    }

    @Test fun windowsLineEndings() {
        val r = parse("Bank: Shinhan\r\n\r\n- [ ] OTP\r\nnote")
        assertEquals(listOf(Pair("Bank", "Shinhan")), r.fields)
        assertEquals(listOf(Check("OTP", false), Text("note")), r.description)
    }

    @Test fun fieldsKeepTheirOrderAcrossTheText() {
        assertEquals(
            listOf(Pair("A", "1"), Group("G", listOf(Pair("B", "2"))), Pair("C", "3")),
            fields("A: 1\ntext\n- G\n  - B: 2\nmore\nC: 3"),
        )
    }

    @Test fun emptyText() {
        assertEquals(MemoParser.Result(emptyList(), emptyList()), parse(""))
        assertEquals(MemoParser.Result(emptyList(), emptyList()), parse("\n \n"))
    }

    @Test fun emptyCheckbox() {
        assertEquals(listOf(Check("", false)), desc("- [ ]"))
    }

    @Test fun copyAllFormat() {
        val r = parse(MemoStore.KO_INBOX)
        assertEquals(
            """
            주소: 부산광역시 해운대구
            - 계좌 번호
              - 신한은행: 000-000-000000
              - 카카오뱅크: 0000-00-0000000

            - [x] Check the daily limit
            - [ ] OTP card in the drawer

            기타 등등
            """.trimIndent(),
            MemoText.format(r.fields, r.description),
        )
    }

    @Test fun copyAllParsesBackToTheSameMemo() {
        val samples = listOf(
            MemoStore.KO_INBOX,
            "Bank: Shinhan\nAccount: 110-123-456789\n\nBefore transfers\n- [x] Check the daily limit\n- [ ] OTP card",
            "- [ ] Charger\n- [ ] Passport",
            "Just a note\n\nwith a gap",
        )
        for (s in samples) {
            val r = parse(s)
            assertEquals(s, r, parse(MemoText.format(r.fields, r.description)))
        }
    }
}
