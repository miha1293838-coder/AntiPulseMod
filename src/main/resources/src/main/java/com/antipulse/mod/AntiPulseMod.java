name: Build AntiPulse Jar
on: [push]
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          java-version: '21'
          distribution: 'temurin'
      - name: Setup Gradle
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.12'
      - name: Build Jar
        run: gradle build
      - uses: actions/upload-artifact@v4
        with:
          name: antipulse-mod
          path: build/libs/*.jar
  
