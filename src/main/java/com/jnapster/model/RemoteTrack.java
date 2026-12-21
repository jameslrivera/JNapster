package com.jnapster.model;

public record RemoteTrack(Peer peer, String id, String artist, String title, String fileName, long size) {
}
