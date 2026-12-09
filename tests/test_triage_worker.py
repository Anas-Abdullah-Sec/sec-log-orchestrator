
import json
import tempfile
import unittest
from pathlib import Path

from workers.triage_worker import analyze_log, is_ipv4


class TestLogTriage(unittest.TestCase):

    def setUp(self):
        self.temp_dir = tempfile.TemporaryDirectory()
        self.log_path = Path(self.temp_dir.name) / "test.log"

    def tearDown(self):
        self.temp_dir.cleanup()

    def test_signal_detection(self):
        self.log_path.write_text(
            "FAILED LOGIN from 192.0.2.10\n"
            "WARN disk usage high\n"
            "ERROR service unavailable\n",
            encoding="utf-8"
        )

        result = analyze_log(self.log_path)

        self.assertEqual(result["total_lines"], 3)
        self.assertEqual(result["signals"]["failed_login"], 1)
        self.assertEqual(result["signals"]["warn"], 1)
        self.assertEqual(result["signals"]["error"], 1)

    def test_suspicious_ip_detection(self):
        self.log_path.write_text(
            "Connection from 198.51.100.23\n"
            "Connection from 198.51.100.23\n"
            "Connection from 192.0.2.10\n",
            encoding="utf-8"
        )

        result = analyze_log(self.log_path)

        self.assertEqual(result["unique_ip_count"], 2)
        self.assertEqual(len(result["suspicious_ips"]), 1)
        self.assertEqual(
            result["suspicious_ips"][0]["ip"],
            "198.51.100.23"
        )

    def test_invalid_ipv4_rejected(self):
        self.assertTrue(is_ipv4("192.168.1.1"))
        self.assertFalse(is_ipv4("999.168.1.1"))
        self.assertFalse(is_ipv4("192.168.1"))

    def test_missing_log_raises_error(self):
        missing_path = Path(self.temp_dir.name) / "missing.log"

        with self.assertRaises(FileNotFoundError):
            analyze_log(missing_path)

    def test_result_is_json_serializable(self):
        self.log_path.write_text(
            "FAILED LOGIN from 192.0.2.10\n",
            encoding="utf-8"
        )

        result = analyze_log(self.log_path)
        encoded = json.dumps(result)
        decoded = json.loads(encoded)

        self.assertEqual(decoded["status"], "ok")
        self.assertIn("signals", decoded)


if __name__ == "__main__":
    unittest.main()
