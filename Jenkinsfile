def deployWar(String file) {
    withEnv(["WAR_FILE=${file}"]) {
        withCredentials([usernamePassword(credentialsId: 'tomcat-manager',
            usernameVariable: 'TC_USER', passwordVariable: 'TC_PASS')]) {
            sh '''
                set +x
                response=$(curl --silent --show-error --fail --connect-timeout 10 --max-time 120 \
                  --user "$TC_USER:$TC_PASS" --upload-file "$WAR_FILE" \
                  "http://127.0.0.1:8081/manager/text/deploy?path=/feedback&update=true")
                printf '%s\n' "$response"
                printf '%s\n' "$response" | grep -q '^OK -'
            '''
        }
    }
}

def checkHealth() {
    sh '''
        curl --fail --silent --show-error --retry 12 --retry-delay 2 \
          --retry-connrefused --max-time 10 http://127.0.0.1:8081/feedback/health | grep -qx OK
    '''
}

pipeline {
    agent any
    options {
        skipDefaultCheckout(true)
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '30', artifactNumToKeepStr: '20'))
    }
    stages {
        stage('Checkout') {
            steps { checkout scm }
        }
        stage('Build') {
nano Jenkinsfile            steps { sh 'mvn -B clean compile' }
        }
        stage('Test') {
            steps { sh 'mvn -B test' }
            post {
                always { junit testResults: 'target/surefire-reports/*.xml', allowEmptyResults: true }
            }
        }
        stage('Package') {
            steps { sh 'mvn -B package -DskipTests && test -s target/student-portal.war' }
        }
        stage('Archive') {
            steps {
                sh 'mkdir -p deploy && cp target/student-portal.war deploy/student-portal.war'
                archiveArtifacts artifacts: 'deploy/student-portal.war', fingerprint: true
            }
        }
        stage('Deploy') {
            when { anyOf { branch 'main'; expression { env.BRANCH_NAME == null } } }
            steps { script { deployWar('deploy/student-portal.war') } }
        }
        stage('Verify') {
            when { anyOf { branch 'main'; expression { env.BRANCH_NAME == null } } }
            steps {
                script {
                    try {
                        checkHealth()
                    } catch (Exception failure) {
                        echo 'Health check failed. Attempting recovery from the last successful build.'
                        try {
                            sh 'rm -rf .rollback'
                            copyArtifacts projectName: env.JOB_NAME, selector: lastSuccessful(),
                                filter: 'deploy/student-portal.war', target: '.rollback', flatten: true
                            deployWar('.rollback/student-portal.war')
                            checkHealth()
                            echo 'Previous successful artifact restored and verified.'
                        } catch (Exception recoveryFailure) {
                            echo "Recovery failed: ${recoveryFailure}"
                        }
                        error 'New deployment failed health verification. Review recovery logs.'
                    }
                }
            }
        }
    }
    post {
        always { echo "Pipeline finished for build ${env.BUILD_NUMBER}." }
    }
}
