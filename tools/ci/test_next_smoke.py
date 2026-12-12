import unittest
import next_smoke

GOOD = ('[INFO]: [PunisherXNext] PunisherX core started on X\n'
        '[INFO]: BAN recorded: BAN 1 target=online:x\n'
        '[INFO]: History of online:x, page 1: 1 entries\n'
        '[INFO]: [PunisherXNext] PunisherX core stopped\n')

class VerdictTests(unittest.TestCase):
    def test_clean_run_passes(self):
        self.assertEqual(next_smoke.verdict(GOOD, 0), [])
    def test_nonzero_exit_fails(self):
        self.assertTrue(next_smoke.verdict(GOOD, 1))
    def test_missing_start_or_stop_fails(self):
        self.assertTrue(next_smoke.verdict('PunisherX core stopped', 0))
        self.assertTrue(next_smoke.verdict('PunisherX core started', 0))
    def test_missing_ban_scenario_fails(self):
        self.assertTrue(next_smoke.verdict(GOOD.replace('BAN recorded', 'BAN rejected'), 0))
        self.assertTrue(next_smoke.verdict(GOOD.replace('1 entries', '0 entries'), 0))
    def test_class_loading_fault_fails(self):
        self.assertTrue(next_smoke.verdict(GOOD + 'NoClassDefFoundError: kotlin/Pair', 0))

if __name__ == '__main__':
    unittest.main()
