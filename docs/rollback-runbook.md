# Rollback runbook

1. Record the failed Jenkins build number, commit and error.
2. Identify the last successful build of the same deployment job. Confirm its deploy/feedback.war artifact is retained.
3. The Verify stage automatically attempts to restore that artifact through Tomcat Manager when health verification fails. Inspect the console for the recovery result.
4. If needed, download the known-good WAR and follow the manual recovery command in README.md.
5. Verify HTTP 200 and OK at http://127.0.0.1:8081/feedback/health. Check the form in the browser.
6. Revert the faulty source commit with git revert, push main and confirm the next pipeline succeeds.
7. Record the failed and restored build numbers, timestamps, logs and screenshots here after the demonstration.
