// CI pipeline for the Group 29 QA automation suites.
// Needs on the Jenkins machine: JDK 21+, Maven, Google Chrome, and the QA Training App running.
// Needs in Jenkins: the "Pipeline", "Git", "JUnit", "Cucumber reports" and "Allure" plugins,
// plus one Allure installation under Manage Jenkins > Tools.

def runModule(String dir) {
    // A broken module is marked as failed, but the remaining modules still run.
    catchError(buildResult: 'FAILURE', stageResult: 'FAILURE') {
        // Failing tests do not stop Maven here; the junit step below marks the stage and build UNSTABLE.
        def goals = "-B clean test -Dheadless=${params.HEADLESS} -DbaseUrl=${params.APP_URL} -Dmaven.test.failure.ignore=true"
        try {
            timeout(time: 20, unit: 'MINUTES') {
                if (isUnix()) {
                    withEnv(['PATH+TOOLS=/opt/homebrew/bin:/usr/local/bin']) {
                        sh "mvn -f '${dir}/pom.xml' ${goals}"
                    }
                } else {
                    bat "mvn -f \"${dir}/pom.xml\" ${goals}"
                }
            }
        } finally {
            junit testResults: "${dir}/target/surefire-reports/TEST-*.xml", allowEmptyResults: true
        }
    }
}

pipeline {
    agent any

    parameters {
        string(name: 'APP_URL', defaultValue: 'http://localhost:8080', description: 'Address of the running QA Training App')
        booleanParam(name: 'HEADLESS', defaultValue: true, description: 'Untick to watch the browser while the UI tests run')
    }

    triggers {
        // Look for new commits about every 5 minutes and build when there are any.
        pollSCM('H/5 * * * *')
    }

    options {
        // The modules share one application database, so builds and modules must not overlap.
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '10'))
        timestamps()
    }

    stages {
        stage('Check application is running') {
            steps {
                script {
                    def check = "curl -s -f -o app-health.json --retry 5 --retry-delay 3 --retry-connrefused ${params.APP_URL}/api/health"
                    def status = isUnix() ? sh(script: check, returnStatus: true) : bat(script: check, returnStatus: true)
                    if (status != 0 || !readFile('app-health.json').contains('"database":"UP"')) {
                        error "QA Training App is not ready at ${params.APP_URL}. Start MySQL and the app, then build again."
                    }
                }
            }
        }
        stage('M1 Dashboard (225026V)') {
            steps { script { runModule('225026V_dashboard_automation') } }
        }
        stage('M2 Users (225043U)') {
            steps { script { runModule('225043U_users_automation') } }
        }
        stage('M3 Categories (225055H)') {
            steps { script { runModule('225055H_categories_automation') } }
        }
        stage('M4 Plants (225122L)') {
            steps { script { runModule('225122L_plant_automation') } }
        }
        stage('M5 Sales (225123P)') {
            steps { script { runModule('225123P_sales_automation') } }
        }
        stage('M6 Client (225126D)') {
            steps { script { runModule('225126D_client_automation/225126D_client_automation') } }
        }
        stage('Publish Cucumber report') {
            steps {
                cucumber fileIncludePattern: '**/target/cucumber.json',
                         reportTitle: 'Group 29 Test Report',
                         buildStatus: 'UNSTABLE'
                archiveArtifacts artifacts: '**/target/cucumber-report.html', allowEmptyArchive: true
            }
        }
        stage('Publish Allure report') {
            steps {
                allure includeProperties: false, results: [[path: '**/target/allure-results']]
            }
        }
    }
}
