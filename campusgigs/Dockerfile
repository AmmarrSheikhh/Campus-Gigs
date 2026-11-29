# --- Build: compile and package target/campus-gigs.jar ---
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

# --- Run: small JRE image with just the jar ---
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/campus-gigs.jar ./target/campus-gigs.jar

# Database settings come from the environment at run time:
#   CAMPUS_GIGS_DB_URL=jdbc:postgresql://<host>:5432/campusgigs
#   CAMPUS_GIGS_DB_USER / CAMPUS_GIGS_DB_PASSWORD
# The app listens on $PORT (default 7070).
ENV PORT=7070
EXPOSE 7070
CMD ["java", "-XX:MaxRAMPercentage=75", "-jar", "target/campus-gigs.jar"]
