"""Recovery checks for transient connection failures during container restart."""
import http.client
from pathlib import Path
import sys
import unittest
from unittest.mock import patch
import urllib.error

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import smoke


class RestartRecoveryTests(unittest.TestCase):
    def test_restart_retries_connection_reset_disconnect_and_unavailable(self):
        failures = [ConnectionResetError(104, 'Connection reset by peer'),
                    http.client.RemoteDisconnected('Server restarting'),
                    urllib.error.HTTPError('http://example/health', 503, 'Unavailable', {}, None),
                    (200, 'http://example/health', '{"status":"UP"}')]
        with patch.object(smoke, 'request', side_effect=failures) as request, patch.object(smoke.time, 'sleep') as sleep:
            smoke.wait_for_readiness(object(), 'http://example')
        self.assertEqual(request.call_count, 4)
        self.assertEqual(sleep.call_count, 3)

    def test_restart_fails_when_service_does_not_recover_by_deadline(self):
        with patch.object(smoke, 'request', side_effect=ConnectionResetError()), \
             patch.object(smoke.time, 'monotonic', side_effect=[0, 121]), \
             patch.object(smoke.time, 'sleep') as sleep:
            with self.assertRaisesRegex(AssertionError, 'no recuperó salud'):
                smoke.wait_for_readiness(object(), 'http://example')
        sleep.assert_not_called()


if __name__ == '__main__':
    unittest.main()
