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

@Component
public class SmppSessionManager {
    private static final Logger log = LoggerFactory.getLogger(SmppSessionManager.class);

    private final SmppProperties props;
    private SMPPSession session;

    public SmppSessionManager(SmppProperties props) {
        this.props = props;
    }

    @PostConstruct
    public void init() {
        try {
            connect();
        } catch (IOException e) {
            throw new IllegalArgumentException(
                    "Cannot established SMPP session to " + props.getHost() + ":" + props.getPort(), e);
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
        SMPPSession s = new SMPPSession();
        s.setEnquireLinkTimer(30_000);
        s.setTransactionTimer(props.getSubmitTimeoutMs());

        BindParameter bind = new BindParameter(
                BindType.BIND_TRX,
                props.getSystemId(),
                props.getPassword(),
                props.getSystemType(),
                TypeOfNumber.UNKNOWN,
                NumberingPlanIndicator.UNKNOWN,
                null
        );

        s.setMessageReceiverListener(new MessageReceiverListener() {
            @Override
            public void onAcceptDeliverSm(DeliverSm deliverSm) throws ProcessRequestException {
                log.debug("Ignoring deliver_sm for message {}", deliverSm.getShortMessage());
            }

            @Override
            public void onAcceptAlertNotification(AlertNotification alertNotification) {

            }

            @Override
            public DataSmResult onAcceptDataSm(DataSm dataSm, Session session) throws ProcessRequestException {
                return null;
            }
        });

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

//    @EventListener(ApplicationReadyEvent.class)
//    public void onReady() {
//        try {
//            connect();
//        } catch (IOException e) {
//            throw new IllegalArgumentException(
//                    "Cannot establish SMPP session to " + props.getHost() + ":" + props.getPort(), e);
//        }
//    }
}
