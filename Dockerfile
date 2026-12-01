# MyWords online demo (Railway / Render). Local use does not need this file.
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app
COPY src ./src
RUN mkdir out && javac --release 17 -encoding UTF-8 -d out $(find src -name "*.java")

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/out ./out
COPY MyWords.html mywords.css browser.js deploy-start.sh ./
RUN chmod +x deploy-start.sh
# data/ holds the .txt files; on Railway mount a volume at /app/data so they survive restarts.
CMD ["./deploy-start.sh"]
