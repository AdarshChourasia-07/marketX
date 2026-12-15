// MarketX CI pipeline.
// Runs on every new commit to the branch this job watches (dev): unit tests, then Docker images.
pipeline {
    agent any

    options {
        timestamps()
        timeout(time: 45, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '20'))
        disableConcurrentBuilds()
    }

    // GitHub cannot reach a Jenkins on localhost, so Jenkins checks GitHub for new commits instead.
    // H/2 = about every 2 minutes, at a minute Jenkins picks to spread load.
    triggers {
        pollSCM('H/2 * * * *')
    }

    stages {
        stage('Versions') {
            steps {
                sh 'java -version && mvn -version && docker version --format "Docker {{.Server.Version}}"'
            }
        }

        stage('Unit tests') {
            steps {
                sh 'mvn -B -ntp test'
            }
            post {
                always {
                    // shows the "Test Result" page and a trend graph on the job
                    junit allowEmptyResults: true, testResults: '**/target/surefire-reports/*.xml'
                }
            }
        }

        stage('Build Docker images') {
            steps {
                sh 'docker compose build'
            }
        }
    }

    post {
        success { echo "Build ${env.BUILD_NUMBER} passed: tests green, images marketx/backend:1.0 and marketx/ui:1.0 rebuilt." }
        failure { echo "Build ${env.BUILD_NUMBER} failed. Open the stage that is red to see why." }
    }
}
