pipeline {
    agent any

    environment {
        APP_IMAGE           = 'suyeonbae/flagd-app:latest'
        UNLEASH_URL         = 'http://localhost:4242'
        UNLEASH_ADMIN_TOKEN = credentials('unleash-admin-token')
        SOURCE_DIR          = './src'
    }

    tools {
        jdk     'JDK-21'
        gradle  'Gradle-9.3.1'
    }

    stages {

        stage('Git Clone') {
            steps {
                git branch: 'main',
                    url: 'https://github.com/MutuusLab2026/flagd-devops-java.git'
            }
        }

        stage('Build') {
            steps {
                bat '''
                    echo build start
                    ./gradlew clean build
                '''
            }
        }

        stage('Flag Reference Check') {
            steps {
                bat '''
                    "C:\\Program Files\\Git\\bin\\bash.exe" -c ^
                    "UNLEASH_URL=%UNLEASH_URL% UNLEASH_ADMIN_TOKEN=%UNLEASH_ADMIN_TOKEN% SOURCE_DIR=%SOURCE_DIR% bash scripts/check-flag-references.sh"
                '''
            }
        }

        stage('SonarQube Analysis') {
            steps {
                withSonarQubeEnv('SonarQube-server') {
                    bat '''
                        echo Running SonarQube analysis
                        gradlew.bat sonarqube ^
                          -Dsonar.host.url=%SONAR_HOST_URL% ^
                          -Dsonar.token=%SONAR_AUTH_TOKEN%
                    '''
                }
            }
        }

        stage('Quality Gate') {
            steps {
                timeout(time: 5, unit: 'MINUTES') {
                    waitForQualityGate abortPipeline: true
                }
            }
        }

        stage('JUnit Test') {
            steps {
                bat 'gradlew.bat test'
            }
            post {
                always {
                    junit 'build/test-results/test/*.xml'
                }
            }
        }

        stage('Docker Build') {
            steps {
                bat "docker build -t %APP_IMAGE% ."
                bat "docker images"
            }
        }

        stage('Push to Docker Hub') {
            steps {
                withCredentials([usernamePassword(credentialsId: 'Docker-Token', usernameVariable: 'DOCKER_USER', passwordVariable: 'DOCKER_PASS')]) {
                    bat 'cmd /c "echo %DOCKER_PASS% | docker login -u %DOCKER_USER% --password-stdin"'
                    bat "docker push %APP_IMAGE%"
                }
            }
        }

        stage('Deploy') {
            steps {
                bat '''
                    docker compose down
                    docker pull %APP_IMAGE%
                    docker compose up -d --force-recreate
                    docker ps
                '''
            }
        }
    }

    post {
        failure {
            echo "빌드 실패 - Flag ORPHAN 검출 또는 SonarQube Quality Gate 미통과"
            // slackSend channel: '#flag-alerts', message: "빌드 실패: ${env.BUILD_URL}"
        }
        success {
            echo "빌드 완료 - 모든 검사 통과"
        }
    }
}
