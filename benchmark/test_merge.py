"""Small in-memory fixtures for the profile merger. No Android device required."""
import unittest

from merge import OWNER, check_journeys, merge, parse


class MergeTest(unittest.TestCase):
    def test_union_keeps_one_rule_per_method_and_only_our_code(self):
        name = OWNER + "Example;"
        method = name + "->draw(I)V"
        phone = [name, "SP" + method, "Landroid/os/Bundle;", OWNER + "benchmark/Smoke;"]
        tv = ["H" + method, "P" + method, name]
        self.assertEqual(name + "\nHSP" + method + "\n", merge([phone, tv]))
        self.assertEqual(merge([tv, phone]), merge([phone, tv]))

    def test_empty_input_cannot_silently_replace_a_real_profile(self):
        for lines in ([], ["# no events"], ["Landroid/app/Activity;"]):
            with self.assertRaises(ValueError):
                parse(lines)

    def test_our_rules_require_explicit_methods_and_class_syntax(self):
        for rule in ("H" + OWNER + "App;", OWNER + "*;", OWNER + "App;->f()V", OWNER + "App"):
            with self.subTest(rule=rule), self.assertRaises(ValueError):
                parse([rule])

    def test_each_launcher_path_is_required(self):
        rules = [
            OWNER + "MainActivity;->onCreate(Landroid/os/Bundle;)V",
            OWNER + "ui/DrawerWindowKt;->DrawerWindow()V",
            OWNER + "ui/tv/TvHomeKt;->TvAllApps()V",
        ]
        check_journeys(rules)
        for index in range(len(rules)):
            with self.assertRaises(ValueError):
                check_journeys(rules[:index] + rules[index + 1:])


if __name__ == "__main__":
    unittest.main()
