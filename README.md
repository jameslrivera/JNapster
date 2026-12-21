# JNapster

A peer-to-peer music sharing app built with JavaFX, inspired by the original Napster.

## Features

- Browse and play the music in your shared folder
- Find other JNapster users on your local network automatically
- Connect to a peer directly by IP address and port
- Search the shared music of every connected peer
- Download songs with live progress
- Player with play/pause, next, previous, seek and volume

## Requirements

- Java 21
- Maven

## Running

```bash
mvn javafx:run
```

## How It Works

Each running copy of JNapster shares the music in your shared folder with other users.

- Peers announce themselves over UDP broadcast on port 6700
- Searches and downloads go over TCP on port 6699
- Downloaded songs are saved to `~/Music/JNapster` by default

You can change your user name, shared folder and download folder on the Settings tab.

## Project Structure

```
src/main/java/com/jnapster
├── App.java
├── library
├── model
├── network
├── player
├── settings
└── ui
src/main/resources/com/jnapster
├── css
└── view
```
