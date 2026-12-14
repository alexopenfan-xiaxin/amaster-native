package org.dpdns.openfan.amaster.nativepilot

import org.junit.Assert.*
import org.junit.Test

class ModelParsingTest {
    @Test fun projectAndAccountShape() {
        val projects = parseProjectList(
            """[{"id":"ky","name":"快音","desc":"说明","price":12,"days":30,"type":"periodic",
                "fields":[{"key":"ky_auth","label":"登录凭证","type":"cookie","required":true}],
                "auth_mode":"fields","qr_login":"","har_domains":["*.example.com"],
                "card_labels":["现金毛"],"result_labels":["总收益","待提现"]}]"""
        )
        val p = projects.single()
        assertEquals("ky", p.id)
        assertEquals(12L, p.price)
        assertTrue(p.fields.single().required)
        assertEquals(listOf("总收益", "待提现"), p.resultLabels)
    }

    @Test fun accountAndOverviewShape() {
        val overview = parseOverview(
            """{"user":{"id":1,"username":"demo","credits":99,"status":"active","qq":"12345"},
                "projects":[],"accounts":[{"id":7,"project_id":"ky","remark":"主号","status":"active",
                "paused_at":null,"primary_value_masked":"138****0000","fields_masked":{"a":"b"},
                "started_at":"2026-01-01T00:00:00.000Z","expires_at":"2026-02-01T00:00:00.000Z",
                "days_left":7,"last_rows":[{"label":"余额","value":"1.00"}],
                "last_at":"2026-01-02T03:04:05.000Z","last_result":null}]}"""
        )
        assertEquals("12345", overview.user?.qq)
        val a = overview.accounts.single()
        assertEquals(7L, a.id)
        assertEquals(7, a.daysLeft)
        assertEquals("1.00", a.lastRows.single().value)
        assertEquals("b", a.fieldsMasked["a"])
    }

    @Test fun queryTaskAndLedgerShape() {
        val sync = parseQueryStart("""{"mode":"sync","rows":[{"label":"总收益","value":"¥1"}],"at":"2026-01-01T00:00:00Z","elapsed_ms":3}""")
        assertTrue(sync.sync)
        assertEquals("总收益", sync.rows.single().label)
        val async = parseQueryStart("""{"mode":"async","task_id":42}""")
        assertFalse(async.sync)
        assertEquals(42L, async.taskId)
        val task = parseTask("""{"status":"done","result":{"rows":[{"label":"a","value":"b"}]},"error_code":null}""")
        assertEquals("done", task.status)
        assertEquals(listOf(ResultRow("a", "b")), task.rows)
        val ledger = parseLedgerPage("""{"items":[{"id":3,"created_at":"2026-01-01T00:00:00Z","kind":"enroll","delta":-5,"balance_after":10,"action":"上车","detail":"快音","reason":"x"}],"has_more":false,"next_before_id":3}""")
        assertEquals("上车", ledger.items.single().action)
        assertEquals(-5L, ledger.items.single().delta)
    }

    @Test fun adminShapes() {
        val users = parseAdminUsers("""[{"id":1,"username":"u","credits":10,"status":"active","created_at":"2026-01-01T00:00:00Z","qq":null,"accounts":2}]""")
        assertEquals(2, users.single().accounts)
        assertNull(users.single().qq)
        val projects = parseAdminProjects("""[{"id":1,"slug":"a","name":"A","description":"","credit_price":1,"validity_days":null,"type":"once","status":"draft","invalid_error_codes":[],"har_domains":[],"card_labels":[],"result_labels":[],"tutorial_md":null,"fields":[{"key":"k","label":"l","type":"text","required":1}]}]""")
        assertEquals("once", projects.single().type)
        assertNull(projects.single().validityDays)
        assertEquals("k", projects.single().fields.single().key)
        assertTrue(projects.single().fields.single().required)
        val batches = parseAdminBatches("""{"batches":[{"issue_batch":"c_1","amount":500,"total":2,"unused":1,"used":1,"void":0,"created_at":"2026-01-01T00:00:00Z","operator":"admin"}]}""")
        assertEquals(1, batches.single().unused)
    }
}
