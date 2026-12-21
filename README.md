# DevOps feedback portal

A Java 21 / Jakarta Servlet WAR deployed to Tomcat 10.1 by Jenkins. The portal accepts feedback into memory, validates input and exposes a health endpoint. Records disappear when the application restarts.

## Start here

This guide assumes an Ubuntu 24.04 VM with internet access and SSH, and that Jenkins and Tomcat run on that same VM. Use an isolated lab VM. The commands below are for the Ubuntu terminal unless explicitly labeled PowerShell. Replace values in angle brackets with your own. Keep the VM private and use SSH forwarding for the web interfaces.

## 1. Prepare the VM

1. Create an Ubuntu 24.04 VM using your preferred VM platform. Allocate about 4 GB RAM, 2 CPUs and 30 GB disk. Enable SSH during installation or install openssh-server afterward.
2. Make sure your Windows computer can reach its SSH port. For a local VM use a bridged or host-only network, or configure the VM's NAT port forwarding for SSH. Record the VM IP and login name.
3. From PowerShell, connect with `ssh <user>@<vm-ip>`. If using a forwarded SSH port, add `-p <port>`.
4. Update and install the tools.

### Example with VirtualBox on Windows

1. Install VirtualBox and download the Ubuntu 24.04 LTS Server ISO from ubuntu.com/download/server.
2. In VirtualBox select New, name the VM DevOps-Ubuntu, choose the ISO and Ubuntu 64-bit. Allocate 4096 MB RAM, 2 CPUs and a 30 GB virtual disk. Start the VM.
3. In the Ubuntu installer select language and keyboard, use the default network and guided storage, create your login and password, and select Install OpenSSH server. Finish installation, reboot and remove the ISO when prompted.
4. Shut down the VM. In Settings > Network > Adapter 1 select NAT. Under Advanced > Port Forwarding add a TCP rule with Host IP 127.0.0.1, Host Port 2222, Guest IP blank and Guest Port 22. Start the VM.
5. For this setup, replace <vm-ip> below with 127.0.0.1 and use SSH port 2222. For example, in PowerShell run

~~~powershell
ssh -p 2222 <user>@127.0.0.1
~~~

Accept the host key on the first connection after checking it belongs to your VM. Enter your Ubuntu password. Use the Ubuntu commands below in this SSH session. For the browser tunnel use

~~~powershell
ssh -p 2222 -L 8080:127.0.0.1:8080 -L 8081:127.0.0.1:8081 <user>@127.0.0.1
~~~

For copying the project use

~~~powershell
scp -P 2222 -r .\feedback-portal <user>@127.0.0.1:~/
~~~

### Install tools

~~~bash
sudo apt update
sudo apt install -y openssh-server openjdk-21-jdk maven git curl wget fontconfig unzip nano
sudo systemctl enable --now ssh
java -version
javac -version
mvn -version
git --version
~~~

Java and Maven should both report Java 21. If Maven uses another Java, check JAVA_HOME and use `sudo update-alternatives --config java` and `sudo update-alternatives --config javac`.

## 2. Install Jenkins

Use the current LTS instructions at https://www.jenkins.io/doc/book/installing/linux/ if the signing key has changed. The following uses the 2026 key.

~~~bash
sudo install -d -m 0755 /etc/apt/keyrings
sudo wget -O /etc/apt/keyrings/jenkins-keyring.asc https://pkg.jenkins.io/debian-stable/jenkins.io-2026.key
echo 'deb [signed-by=/etc/apt/keyrings/jenkins-keyring.asc] https://pkg.jenkins.io/debian-stable binary/' | sudo tee /etc/apt/sources.list.d/jenkins.list
sudo apt update
sudo apt install -y jenkins
sudo systemctl enable --now jenkins
sudo systemctl status jenkins --no-pager
sudo cat /var/lib/jenkins/secrets/initialAdminPassword
~~~

On Windows PowerShell open an SSH tunnel and leave it running.

~~~powershell
ssh -L 8080:127.0.0.1:8080 -L 8081:127.0.0.1:8081 <user>@<vm-ip>
~~~

Open http://localhost:8080 in your browser. Paste the initial password, select suggested plugins, create an administrator and finish setup. Install any missing plugins under Manage Jenkins > Plugins > Available plugins. You need Pipeline, Git, Credentials Binding, JUnit and Copy Artifact. Restart Jenkins if requested. Under Manage Jenkins > Nodes, ensure the built-in node has one executor for this isolated lab. This example runs jobs on the controller; use a separate agent for shared environments.

## 3. Install Tomcat 10.1

Visit https://tomcat.apache.org/download-10.cgi and copy the current 10.1 binary core tar.gz URL and its SHA-512 checksum. The example below uses 10.1.63. If that version is no longer on the download mirror, replace both the version and URL with the current 10.1 release. Verify the SHA-512 against the published checksum before extracting.

~~~bash
TC_VERSION=10.1.63
cd /tmp
wget "https://dlcdn.apache.org/tomcat/tomcat-10/v${TC_VERSION}/bin/apache-tomcat-${TC_VERSION}.tar.gz"
wget "https://dlcdn.apache.org/tomcat/tomcat-10/v${TC_VERSION}/bin/apache-tomcat-${TC_VERSION}.tar.gz.sha512"
sha512sum "apache-tomcat-${TC_VERSION}.tar.gz"
cat "apache-tomcat-${TC_VERSION}.tar.gz.sha512"
~~~

After the hashes match, install it. These commands assume /opt/tomcat does not already exist.

~~~bash
sudo useradd --system --home-dir /opt/tomcat --shell /usr/sbin/nologin tomcat
sudo tar -xzf "apache-tomcat-${TC_VERSION}.tar.gz" -C /opt
sudo ln -s "/opt/apache-tomcat-${TC_VERSION}" /opt/tomcat
sudo chown -R tomcat:tomcat /opt/tomcat/logs /opt/tomcat/temp /opt/tomcat/work /opt/tomcat/webapps
sudo sed -i 's/port="8080" protocol="HTTP\/1.1"/port="8081" address="127.0.0.1" protocol="HTTP\/1.1"/' /opt/tomcat/conf/server.xml
grep '8081' /opt/tomcat/conf/server.xml
~~~

If grep prints nothing, edit /opt/tomcat/conf/server.xml with sudo nano and change the HTTP Connector to port 8081 with address 127.0.0.1. Leave other connectors unchanged.

Create the service. Run both commands in the same terminal so JAVA_HOME is populated.

~~~bash
JAVA_HOME=$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")
sudo tee /etc/systemd/system/tomcat.service > /dev/null <<EOF
[Unit]
Description=Apache Tomcat
After=network.target

[Service]
Type=simple
User=tomcat
Group=tomcat
Environment="JAVA_HOME=$JAVA_HOME"
Environment="CATALINA_HOME=/opt/tomcat"
Environment="CATALINA_BASE=/opt/tomcat"
ExecStart=/opt/tomcat/bin/catalina.sh run
SuccessExitStatus=143
Restart=on-failure

[Install]
WantedBy=multi-user.target
EOF
~~~

## 4. Configure Tomcat deployment credentials

Generate a strong password using `openssl rand -hex 24` and save it in your password manager. Open `sudo nano /opt/tomcat/conf/tomcat-users.xml`. Inside the existing tomcat-users element, add a role and user, replacing YOUR_RANDOM_PASSWORD with the generated value.

~~~xml
<role rolename="manager-script"/>
<user username="jenkins-deploy" password="YOUR_RANDOM_PASSWORD" roles="manager-script"/>
~~~

Save the file. Make sure Tomcat can read it. Keep it out of Git. The default Manager application restricts access to local requests. Start Tomcat and check it.

~~~bash
sudo chown root:tomcat /opt/tomcat/conf/tomcat-users.xml
sudo chmod 640 /opt/tomcat/conf/tomcat-users.xml
sudo systemctl daemon-reload
sudo systemctl enable --now tomcat
sudo systemctl status tomcat --no-pager
curl -I http://127.0.0.1:8081/
~~~

If Tomcat fails, run `sudo journalctl -u tomcat -n 80 --no-pager`. Check the port with `ss -ltn`. The root URL may return 404 if the ROOT app is absent. A response shows the server is listening.

## 5. Put the source on the VM

Extract the supplied ZIP on Windows. In PowerShell, change to the extracted folder's parent and copy the project to the VM. The folder must contain pom.xml and Jenkinsfile.

~~~powershell
scp -r .\feedback-portal <user>@<vm-ip>:~/
~~~

If using a forwarded SSH port, add `-P <port>` to scp. Alternatively, download the ZIP directly on the VM and unzip it there.

On Ubuntu run the local checks.

~~~bash
cd ~/feedback-portal
mvn clean
mvn test
mvn package
ls -lh target/feedback.war
~~~

The tests should pass and the WAR should exist. The first build needs internet access to Maven Central. Inspect target/surefire-reports for test results.

## 6. Create the Git repository and branches

Create an empty repository on GitHub. Do not initialize it with a README. Use its HTTPS URL below. Configure your Git identity and commit the project.

~~~bash
cd ~/feedback-portal
git init -b main
git config user.name "Your Name"
git config user.email "you@example.com"
git add .
git status
git commit -m "feat: add feedback portal and CI pipeline"
git remote add origin https://github.com/<owner>/<repo>.git
git push -u origin main
git switch -c dev
git push -u origin dev
git switch -c feature/improve-heading
~~~

For a private repository, use a GitHub personal access token or SSH key with appropriate repository access. Never put tokens in source files. Edit the heading in src/main/webapp/index.html, then commit and merge into dev and main.

~~~bash
git add src/main/webapp/index.html
git commit -m "feat: improve portal heading"
git push -u origin feature/improve-heading
git switch dev
git merge --no-ff feature/improve-heading
git push
git switch main
git merge --no-ff dev
git push
git log --oneline --graph --all
~~~

If your course requires pull requests, create and merge them on GitHub for feature to dev and dev to main, then run git pull on the local branches.

## 7. Configure Jenkins credentials and job

1. Open Manage Jenkins > Credentials > System > Global credentials > Add Credentials.
2. Choose Username with password. Username is jenkins-deploy, password is the Tomcat password from step 4, and ID is exactly tomcat-manager. Save.
3. For a private Git repository, add a separate Git credential with read access. Select it in the job's SCM settings.
4. Select New Item, name it feedback-pipeline, choose Pipeline and select OK.
5. Under Pipeline choose Pipeline script from SCM. Select Git, enter the repository URL, select credentials if needed, and set Branch Specifier to */main. Set Script Path to Jenkinsfile. Save.
6. Under Build Triggers enable Poll SCM and enter H/2 * * * *. This checks for changes approximately every two minutes. Save.
7. Select Build Now. Open the build's Console Output and Pipeline Steps. Check out, Build, Test, Package, Archive, Deploy and Verify should succeed. The standalone job always builds main. A multibranch job can use the included branch condition to deploy only main.

The job uses the Ubuntu node's mvn, git and curl. If Jenkins cannot find them, verify with `sudo -u jenkins -H sh -c 'java -version; mvn -version; git --version; curl --version'`. Configure the node environment or PATH if required. The Jenkins service account must be able to reach GitHub and Maven Central.

## 8. Verify the deployed application

With the SSH tunnel running, open http://localhost:8081/feedback/ in Windows. Fill in a name, email, message and rating, then submit. You should see a confirmation. Open http://localhost:8081/feedback/health and look for OK.

On Ubuntu run

~~~bash
curl -i http://127.0.0.1:8081/feedback/health
curl -i -X POST http://127.0.0.1:8081/feedback/submit \
  --data-urlencode 'name=Asha' --data-urlencode 'email=asha@example.com' \
  --data-urlencode 'message=Great mentoring support' --data-urlencode 'rating=5'
sudo journalctl -u tomcat -n 60 --no-pager
~~~

Expect HTTP 200, OK and the submission confirmation. Jenkins archives deploy/feedback.war. Open the build's Artifacts link and record the build number and Git commit.

## 9. Demonstrate failure and recovery

First retain a successful build and its archived WAR. Do these demonstrations only in the lab.

### Test failure

1. On a feature branch from dev, edit acceptsValidFeedback in src/test/java/example/FeedbackTest.java. Replace its assertion with the following deliberately failing assertion.

~~~java
assertThrows(IllegalArgumentException.class, () -> new Feedback("Asha", "asha@example.com", "Helpful", 5));
~~~
2. Commit and push the feature branch, merge through dev to main using step 6's pattern, then let Jenkins poll or select Build Now.
3. Confirm Test fails and Deploy is skipped. Save the failed console log and test report. The existing application should still respond.
4. On main, use `git revert <bad-commit>` for the actual test-change commit. Push main. If the merge was a fast-forward the test commit is directly on main. If it was a merge commit, reverting the underlying test commit is sufficient. Bring dev up to date with main before future work. Confirm the next build succeeds.

### Health failure and automatic rollback

1. Record the latest successful build number.
2. On a new feature branch change HealthServlet.java so doGet sets HTTP 503 using `resp.setStatus(503);` before writing OK. Commit, merge through dev to main, and push.
3. Jenkins should deploy the new WAR, fail Verify, then use Copy Artifact to restore the last successful build's WAR and check health again. The build remains failed so the incident is visible.
4. Check the console for the recovery message and run the health curl again. If recovery fails, inspect the console, credentials, Tomcat logs and archived artifacts. The first deployment has no earlier successful artifact to restore.
5. Revert the health change with `git revert <bad-commit>`, push main and confirm a successful build. Synchronize dev with main.

For manual recovery, download a known-good deploy/feedback.war from a successful Jenkins build. From the VM, upload it with Tomcat Manager. Enter the password when curl prompts, and verify the response starts with OK.

~~~bash
curl --fail --show-error --user jenkins-deploy --upload-file /path/to/feedback.war \
  'http://127.0.0.1:8081/manager/text/deploy?path=/feedback&update=true'
curl -i http://127.0.0.1:8081/feedback/health
~~~

If the Manager returns FAIL even with HTTP 200, inspect its response and logs. Keep the known-good build and record the recovery time.

## 10. Collect the submission evidence

Create docs/screenshots and save screenshots with descriptive names. Avoid showing passwords or tokens. Capture

1. Repository URL, branches and Git history.
2. Source tree, pom.xml and Jenkinsfile.
3. Successful Jenkins stages, console and test results.
4. Failed test build and skipped deployment.
5. Archived WAR and build number.
6. Browser home page, successful form submission and URL.
7. Health curl output and Tomcat log excerpts.
8. Failed health check, recovery log and restored health output.

Save text logs where possible. Write docs/architecture.md with the flow Git → Jenkins → Maven tests/WAR → Tomcat → health check. Write docs/setup-guide.md with your VM configuration, versions and steps. Write docs/rollback-runbook.md with the failed build, restored build number, commands and verification. Commit and push the documentation. Do not commit credentials or private user feedback.

The optional dataset is unnecessary for this project. In the report state “Dataset not required; primary project input is source-code changes.”

## 11. Write the report and record the video

Include the problem, objectives, architecture, tools and versions, branch strategy, pipeline stages, tests, deployment, health check, failure and rollback evidence, lessons and limitations. Include the Git URL and your screenshots. Record a 5–10 minute video showing the architecture, source, successful pipeline, application form, health check, failed test and rollback. Use your actual build numbers and results.

## Troubleshooting

- Port conflict: run `ss -ltn` and confirm Jenkins uses 8080 and Tomcat 8081.
- Jenkins cannot find mvn: check the service account's PATH and restart Jenkins after changing its environment.
- Manager 401: check the Jenkins credential and Tomcat user password. Manager 403: check manager-script role and the local access restriction. Both services must be on the same VM for this guide.
- Manager FAIL: read the response and Tomcat logs. Check Tomcat owns webapps and has write access to work, temp and logs.
- WAR missing: run `mvn clean package` and inspect target/feedback.war.
- Health fails: run the curl command locally and inspect `sudo journalctl -u tomcat -n 100 --no-pager`.
- Rollback cannot find an artifact: check Copy Artifact is installed and the same job has a previous successful build with its artifact retained.
