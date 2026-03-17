# Java 21 (OpenJDK) 기반 이미지 사용
FROM eclipse-temurin:21-jdk
# 컨테이너 내부 작업 디렉토리를 /app으로 설정
WORKDIR /app
# 로컬의 build/libs 폴더에 있는 jar 파일을
# 컨테이너의 /app/app.jar로 복사
COPY build/libs/*.jar app.jar
# 컨테이너 실행 시 실행될 기본 명령어
# java -jar app.jar 실행 (Spring Boot 애플리케이션 실행)
ENTRYPOINT ["java","-jar","app.jar"]