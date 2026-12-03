import shutil,tempfile,unittest
import runner
class RunnerTests(unittest.TestCase):
 def setUp(self):self.root=tempfile.mkdtemp();runner.ROOT=self.root
 def tearDown(self):shutil.rmtree(self.root,ignore_errors=True)
 def test_bash_shared_workspace(self):
  r=runner.evaluate({"shell":"BASH","setupScript":"printf seed > x.txt","commandScript":"printf -- '-done' >> x.txt","validationScript":"cat x.txt","timeoutSeconds":5})
  self.assertEqual((r["setupExitCode"],r["commandExitCode"],r["validationExitCode"]),(0,0,0));self.assertEqual(r["validationOutput"],"seed-done")
 def test_timeout(self):
  r=runner.evaluate({"shell":"BASH","setupScript":"","commandScript":"sleep 3","validationScript":"true","timeoutSeconds":1});self.assertEqual(r["phase"],"command");self.assertTrue(r["timedOut"])
 def test_shell_validation(self):
  with self.assertRaises(runner.RequestError):runner.validate({"shell":"CMD","setupScript":"","commandScript":"x","validationScript":"x","timeoutSeconds":3})
 def test_script_limit(self):
  with self.assertRaises(runner.RequestError):runner.validate({"shell":"BASH","setupScript":"","commandScript":"x"*(runner.MAX_SCRIPT+1),"validationScript":"x","timeoutSeconds":3})
 @unittest.skipUnless(shutil.which("pwsh") and __import__("os").environ.get("ZHIXUE_POWERSHELL_TESTS")=="1","PowerShell integration test runs inside the built command-runner image")
 def test_powershell_file_result(self):
  r=runner.evaluate({"shell":"POWERSHELL","setupScript":"Set-Content x.txt seed","commandScript":"Add-Content x.txt done","validationScript":"Get-Content -Raw x.txt","timeoutSeconds":15});self.assertEqual(r["validationExitCode"],0,f"runner result: {r}");self.assertIn("done",r["validationOutput"])
if __name__=="__main__":unittest.main()
