import sys
import unittest
from pathlib import Path

SERVICE_DIR = Path(__file__).resolve().parents[1]
if str(SERVICE_DIR) not in sys.path:
    sys.path.insert(0, str(SERVICE_DIR))

from app.service.ai_service import AIService, RiskLevel, ViolationType  # noqa: E402


class AIServiceAuditTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.service = AIService()

    def test_empty_text_returns_low_none_with_reason(self):
        result = self.service.audit_text("   ")
        self.assertEqual(result.risk_level, RiskLevel.LOW)
        self.assertEqual(result.violation_type, ViolationType.NONE)
        self.assertIn("内容为空", result.suggestion)

    def test_no_keyword_is_deterministic_low_with_auditable_reason(self):
        text = "今天天气很好，适合散步"
        first = self.service.audit_text(text).to_dict()
        self.assertEqual(first["risk_level"], RiskLevel.LOW)
        self.assertEqual(first["violation_type"], ViolationType.NONE)
        self.assertIn("未命中", first["suggestion"])
        self.assertIn("规则兜底", first["suggestion"])
        self.assertIn("v2", first["suggestion"])

        seen = {tuple(sorted(self.service.audit_text(text).to_dict().items())) for _ in range(100)}
        self.assertEqual(len(seen), 1, "no-keyword audit must be deterministic across repeated calls")

    def test_pornography_threshold_medium_and_high(self):
        medium = self.service.audit_text("这是色情内容")
        high = self.service.audit_text("色情色情色情")
        self.assertEqual(medium.violation_type, ViolationType.PORNOGRAPHY)
        self.assertEqual(medium.risk_level, RiskLevel.MEDIUM)
        self.assertEqual(high.violation_type, ViolationType.PORNOGRAPHY)
        self.assertEqual(high.risk_level, RiskLevel.HIGH)

    def test_violence_threshold_medium_and_high(self):
        medium = self.service.audit_text("发生暴力事件")
        high = self.service.audit_text("暴力暴力暴力")
        self.assertEqual(medium.violation_type, ViolationType.VIOLENCE)
        self.assertEqual(medium.risk_level, RiskLevel.MEDIUM)
        self.assertEqual(high.violation_type, ViolationType.VIOLENCE)
        self.assertEqual(high.risk_level, RiskLevel.HIGH)

    def test_advertising_threshold_medium_and_high(self):
        medium = self.service.audit_text("广告广告")
        high = self.service.audit_text("广告广告广告广告广告")
        self.assertEqual(medium.violation_type, ViolationType.ADVERTISING)
        self.assertEqual(medium.risk_level, RiskLevel.MEDIUM)
        self.assertEqual(high.violation_type, ViolationType.ADVERTISING)
        self.assertEqual(high.risk_level, RiskLevel.HIGH)

    def test_political_threshold_medium_and_high(self):
        medium = self.service.audit_text("涉及政治话题")
        high = self.service.audit_text("政治政治")
        self.assertEqual(medium.violation_type, ViolationType.POLITICAL)
        self.assertEqual(medium.risk_level, RiskLevel.MEDIUM)
        self.assertEqual(high.violation_type, ViolationType.POLITICAL)
        self.assertEqual(high.risk_level, RiskLevel.HIGH)

    def test_multiple_types_keep_first_match_order(self):
        result = self.service.audit_text("色情广告")
        self.assertEqual(result.violation_type, ViolationType.PORNOGRAPHY)
        self.assertEqual(result.risk_level, RiskLevel.MEDIUM)

    def test_summary_endpoint_behavior_unchanged(self):
        short = self.service.summarize_text("短文本", max_length=100)
        self.assertEqual(short.summary, "短文本")
        self.assertEqual(short.original_length, 3)

        long_text = "第一句话讲的是内容审核。第二句话讲的是工单流程。第三句话讲的是规则引擎。第四句话讲的是结果复核。"
        long_result = self.service.summarize_text(long_text, max_length=20)
        self.assertGreater(long_result.original_length, 20)
        self.assertLessEqual(long_result.summary_length, 20)
        self.assertTrue(long_result.summary)


if __name__ == "__main__":
    unittest.main()