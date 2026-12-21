# Architecture

Developer → Git repository (feature → dev → main) → Jenkins → Maven → Tomcat → health endpoint

Jenkins checks out the selected commit, compiles the source, runs JUnit tests, packages a WAR and archives it. The main job uploads the WAR through Tomcat Manager and checks /feedback/health. A failed test prevents deployment. A failed health check attempts to restore the last successful build's archived WAR and verifies it again.

Jenkins and Tomcat run on the same isolated Ubuntu VM. Jenkins uses port 8080 and Tomcat listens on 127.0.0.1:8081. SSH forwarding provides browser access. The app stores feedback in memory, so records are lost on redeployment.
