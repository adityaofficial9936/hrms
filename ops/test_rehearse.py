import tempfile
import unittest
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from unittest.mock import patch

from rehearse import copy_checked, digest, monitor, probe


class RehearsalTests(unittest.TestCase):
    def test_bad_checksum_stops_restore(self):
        with tempfile.TemporaryDirectory() as folder:
            source = Path(folder) / "backup"
            source.write_bytes(b"unexpected")
            with self.assertRaises(ValueError):
                copy_checked(source, source.parent / "trial", "0" * 64)

    def test_concurrent_restore_never_overwrites(self):
        with tempfile.TemporaryDirectory() as folder:
            source = Path(folder) / "backup"
            source.write_bytes(b"synthetic")
            dst = source.parent / "restore"
            with ThreadPoolExecutor(2) as pool:
                jobs = [pool.submit(copy_checked, source, dst, digest(source)) for _ in range(2)]
            self.assertCountEqual([type(job.exception()) for job in jobs],
                                  [type(None), FileExistsError])
            self.assertEqual(digest(dst), digest(source))

    @patch("rehearse.HTTPConnection")
    def test_bad_responses_fail_closed(self, http):
        response = http.return_value.getresponse.return_value
        response.getheader.return_value = "11034751-c806-466e-a72d-2f552154a26f"
        for code, data in [(503, b'{"status":"UP"}'), (200, b'{"status":"DOWN"}'),
                           (200, b'{}'), (200, b'bad')]:
            response.status = code
            response.read.return_value = data
            self.assertFalse(probe("readiness")["up"])
        response.read.return_value = b'{"status":"UP"}'
        self.assertTrue(probe("liveness")["up"])
        response.getheader.return_value = None
        self.assertFalse(probe("readiness")["up"])

    @patch("rehearse.probe")
    def test_one_failed_probe_alerts(self, fake):
        fake.side_effect = [{"up": True}, {"up": False}]
        self.assertTrue(monitor()["alert"])
