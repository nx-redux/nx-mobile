"""Local check of the device runs' exit codes (no device): python3 -m unittest test_exit_codes, from this folder."""

import unittest

import state_grid
import sync_test


def row(core, bp, pb):
    r = state_grid.Row(core, "TAG")
    r.bp, r.pb = bp, pb
    return r


class StateGridExit(unittest.TestCase):
    def test_all_cells_passed(self):
        self.assertEqual(0, state_grid.exit_code([row("gambatte", "PASS", "PASS")], None))

    def test_a_failed_cell(self):
        self.assertEqual(1, state_grid.exit_code([row("gambatte", "PASS", "PASS"), row("mgba", "PASS", "FAIL")], None))

    def test_a_cell_that_never_ran(self):
        for cell in ("no ROM", "n/a", "-"):
            self.assertEqual(1, state_grid.exit_code([row("gambatte", cell, "PASS")], None))

    def test_the_control_core_may_fail(self):
        self.assertEqual(0, state_grid.exit_code([row("gambatte", "PASS", "PASS"),
                                                  row("mupen64plus_next", "FAIL", "FAIL")], None))

    def test_a_stopped_run_and_an_empty_grid(self):
        self.assertEqual(1, state_grid.exit_code([row("gambatte", "PASS", "PASS")], "STOP: the Brick left adb"))
        self.assertEqual(1, state_grid.exit_code([], None))


class SyncTestExit(unittest.TestCase):
    def test_scenarios(self):
        self.assertEqual(0, sync_test.exit_code([("1", True, [])], False))
        self.assertEqual(1, sync_test.exit_code([("1", True, []), ("2", False, [])], False))

    def test_a_run_that_stopped_before_or_between_scenarios(self):
        self.assertEqual(1, sync_test.exit_code([], True))
        self.assertEqual(1, sync_test.exit_code([("1", True, [])], True))
        self.assertEqual(1, sync_test.exit_code([], False))


if __name__ == "__main__":
    unittest.main()
