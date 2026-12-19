package io.github.harshaggarwal18.stackup.domain

import com.google.common.truth.Truth.assertThat
import io.github.harshaggarwal18.stackup.core.MassUnit
import io.github.harshaggarwal18.stackup.data.db.entity.SetType
import io.github.harshaggarwal18.stackup.domain.plan.PlanParser
import io.github.harshaggarwal18.stackup.domain.plan.WeightSpec
import org.junit.Test
import java.math.BigDecimal

class PlanParserTest {
    private val header = PlanParser.COLUMNS.joinToString(",")
    private fun parse(text: String) = PlanParser.parse(PlanParser.table(text), MassUnit.KG)

    @Test fun readsAnAiReplyInsideACodeBlock() {
        val reply = """Here is your plan:
```csv
$header
Upper Lower,1,1,Upper A,1,,Barbell Bench Press,2,10,40,kg,,,,,1:00,warmup,
Upper Lower,1,1,Upper A,1,,Barbell Bench Press,3,6-8,60,kg,,,8,,2:00,,"Pause, then press"
Upper Lower,1,1,Upper A,2,A,Plank,3,,,,0:45,,,,,,
Upper Lower,1,2,Rest,,,,,,,,,,,,,,
Upper Lower,1,3,Lower A,1,,Pull-Up,3,AMRAP,BW+10,kg,,,,2,,,
Upper Lower,1,3,Lower A,2,,Treadmill Running,1,,,,20:00,3 km,,,,,
```
Good luck!"""
        val p = parse(reply)
        assertThat(p.issues.filter { it.error }).isEmpty()
        assertThat(p.ok).isTrue()
        assertThat(p.name).isEqualTo("Upper Lower")
        assertThat(p.days.map { it.name }).containsExactly("Upper A", "Rest", "Lower A").inOrder()
        assertThat(p.days[1].rest).isTrue()
        val bench = p.days[0].exercises[0]
        assertThat(bench.groups).hasSize(2)
        assertThat(bench.groups[0].setType).isEqualTo(SetType.WARMUP)
        assertThat(bench.groups[1].repsMin).isEqualTo(6)
        assertThat(bench.groups[1].repsMax).isEqualTo(8)
        assertThat(bench.groups[1].rpeX10).isEqualTo(80)
        assertThat(bench.groups[1].restS).isEqualTo(120)
        assertThat(bench.notes).isEqualTo("Pause, then press")
        assertThat((bench.groups[1].weight as WeightSpec.Load).value).isEqualTo(BigDecimal("60"))
        assertThat(p.days[0].exercises[1].superset).isEqualTo('A')
        assertThat(p.days[0].exercises[1].groups[0].durationMs).isEqualTo(45_000)
        val pull = p.days[2].exercises[0].groups[0]
        assertThat(pull.amrap).isTrue()
        assertThat((pull.weight as WeightSpec.Bodyweight).added).isEqualTo(BigDecimal("10"))
        assertThat(pull.rir).isEqualTo(2)
        assertThat(p.days[2].exercises[1].groups[0].distanceMm).isEqualTo(3_000_000)
    }

    @Test fun semicolonsPercentAndWarnings() {
        val p = parse("day;day_name;exercise;sets;reps;weight;colour\n1;Push;Bench;3;5;70%;red\n1;Push;Dips;;8;BW;")
        assertThat(p.ok).isTrue()
        assertThat((p.days[0].exercises[0].groups[0].weight as WeightSpec.Percent).x10).isEqualTo(700)
        assertThat(p.days[0].exercises[1].groups[0].sets).isEqualTo(1)
        assertThat(p.issues.filter { !it.error }.map { it.message }.joinToString()).contains("colour")
    }

    @Test fun badCellsBlockImportWithRowNumbers() {
        val p = parse("$header\nX,1,1,Push,1,,Bench,3,lots,heavy,kg,,,,,,,\nX,1,0,Push,1,,Bench,3,5,,,,,,,,,")
        assertThat(p.ok).isFalse()
        val rows = p.issues.filter { it.error }.map { it.row }
        assertThat(rows).containsAtLeast(2, 3)
    }

    @Test fun missingColumnsAndEmptyText() {
        assertThat(parse("hello world").ok).isFalse()
        assertThat(parse("day,exercise\n1,Bench").issues.first().message).contains("day_name")
        assertThat(PlanParser.duration("1:30")).isEqualTo(90_000)
        assertThat(PlanParser.duration("45")).isEqualTo(45_000)
        assertThat(PlanParser.duration("1:75")).isNull()
    }
}
