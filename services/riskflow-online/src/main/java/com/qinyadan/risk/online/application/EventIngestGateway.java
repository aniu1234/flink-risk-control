package com.qinyadan.risk.online.application;

import com.qinyadan.risk.contracts.credential.CredentialScope;
import com.qinyadan.risk.contracts.event.EventIngestCommand;
import com.qinyadan.risk.contracts.event.EventIngestReceipt;

public interface EventIngestGateway {
    EventIngestReceipt record(EventIngestCommand command);

    EventIngestReceipt find(CredentialScope scope, String eventId);

    EventIngestReceipt replay(EventIngestCommand command);
}
