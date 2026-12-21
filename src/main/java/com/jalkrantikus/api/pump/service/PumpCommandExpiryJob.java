package com.jalkrantikus.api.pump.service;

import java.time.Clock;
import java.util.EnumSet;

import com.jalkrantikus.api.pump.model.CommandStatus;
import com.jalkrantikus.api.pump.repository.PumpCommandRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Marks commands EXPIRED when the gateway hasn't reported an outcome by their expiry time. */
@Component
public class PumpCommandExpiryJob {
    private static final Logger log = LoggerFactory.getLogger(PumpCommandExpiryJob.class);

    private final PumpCommandRepository commands;
    private final Clock clock;

    public PumpCommandExpiryJob(PumpCommandRepository commands, Clock clock) {
        this.commands = commands;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${pump.command-expiry-check-interval:PT30S}", initialDelayString = "PT30S")
    public void expire() {
        int n = commands.expireOpen(clock.instant(),
                EnumSet.of(CommandStatus.PENDING, CommandStatus.SENT, CommandStatus.ACKNOWLEDGED), CommandStatus.EXPIRED);
        if (n > 0) log.info("Marked {} pump command(s) as expired", n);
    }
}
