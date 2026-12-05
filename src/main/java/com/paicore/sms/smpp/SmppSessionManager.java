package com.paicore.sms.smpp;

import com.paicore.sms.config.SmppProperties;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.jsmpp.bean.*;
import org.jsmpp.extra.ProcessRequestException;
import org.jsmpp.session.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class SmppSessionManager {
    private static final Logger log = LoggerFactory.getLogger(SmppSessionManager.class);

    private final SmppProperties props;
    private SMPPSession session;

    private final ScheduledExecutorService reconnectScheduler =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "smpp-reconnect");
                t.setDaemon(true);
                return t;
            });

    private final AtomicBoolean reconnecting = new AtomicBoolean(false);
    private final AtomicBoolean shutdownRequested = new AtomicBoolean(false);

    public SmppSessionManager(SmppProperties props) {
        this.props = props;
    }

    @PostConstruct
    public void init() {
        tryConnect();
        reconnectScheduler.scheduleWithFixedDelay(
                this::tryConnect,
                props.getReconnectIntervalMs(),
                props.getReconnectIntervalMs(),
                TimeUnit.MILLISECONDS
        );
        log.info("SMPP reconnect scheduler started (interval={} ms)", props.getReconnectIntervalMs());
    }

    private void tryConnect() {
        if (shutdownRequested.get()) return;
        if (isBound()) return;
        if (!reconnecting.compareAndSet(false, true)) {
            log.debug("Reconnect already in progress, skipping this tick");
            return;
        }
        try {
            connect();
        } catch (Exception e) {
            log.warn("SMPP reconnect failed (will retry in {} ms): {}", props.getReconnectIntervalMs(), e.getMessage());
        } finally {
            reconnecting.set(false);
        }
    }

    /**
     * Opens a single SMPPSession and binds as transceiver.
     * Fails fast if the bind cannot be established.
     */
    public synchronized void connect() throws IOException {
        if (session != null && session.getSessionState().isBound()) {
            return;
        }
        if (session != null) {
            try { session.close(); } catch (Exception ignored) {}
        }

        SMPPSession s = new SMPPSession();
        s.setEnquireLinkTimer(30_000);
        s.setTransactionTimer(props.getSubmitTimeoutMs());
        s.setMessageReceiverListener(new MessageReceiverListener() {
            @Override
            public void onAcceptDeliverSm(DeliverSm deliverSm) throws ProcessRequestException {
                log.debug("Ignoring deliver_sm (DLR not processed)");
            }

            @Override
            public void onAcceptAlertNotification(AlertNotification alertNotification) {

            }

            @Override
            public DataSmResult onAcceptDataSm(DataSm dataSm, Session session) throws ProcessRequestException {
                return null;
            }
        });

        BindParameter bind = new BindParameter(
                BindType.BIND_TRX,
                props.getSystemId(),
                props.getPassword(),
                props.getSystemType(),
                TypeOfNumber.UNKNOWN,
                NumberingPlanIndicator.UNKNOWN,
                null
        );

        log.info("Connecting to SMPP {}:{} as system_id={}", props.getHost(), props.getPort(), props.getSystemId());
        s.connectAndBind(props.getHost(), props.getPort(), bind, (int) props.getConnectionTimeoutMs());

        this.session = s;
        log.info("SMPP session bound (transceiver) to {}:{}", props.getHost(), props.getPort());
    }

    public SMPPSession getSession() {
        return session;
    }

    public boolean isBound() {
        return session != null && session.getSessionState().isBound();
    }

    @PreDestroy
    public synchronized void shutdown() {
        shutdownRequested.set(true);
        reconnectScheduler.shutdownNow();
        if (session == null) return;
        try {
            if (session.getSessionState().isBound()) {
                log.info("Unbinding SMPP session");
                session.unbindAndClose();
                log.info("SMPP session closed");
            } else {
                session.close();
            }
        } catch (Exception e) {
            log.warn("Error closing SMPP session: {}", e.getMessage(), e);
        } finally {
            session = null;
        }
    }
}
