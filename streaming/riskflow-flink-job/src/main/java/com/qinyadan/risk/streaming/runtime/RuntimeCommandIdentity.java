package com.qinyadan.risk.streaming.runtime;

/** Minimal trusted routing identity extracted before full snapshot verification. */
public record RuntimeCommandIdentity(
        RuntimeScopeKey scope, String releaseId, long snapshotVersion, String stage) {}
