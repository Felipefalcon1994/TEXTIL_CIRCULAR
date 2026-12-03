FROM eclipse-temurin:21-jdk
WORKDIR /app
COPY . .
RUN sh mvnw clean package -DskipTests && mv target/*.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]