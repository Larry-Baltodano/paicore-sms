package com.paicore.sms.smpp;

import com.paicore.sms.config.SmppProperties;
import org.jsmpp.InvalidResponseException;
import org.jsmpp.PDUException;
import org.jsmpp.bean.*;
import org.jsmpp.extra.NegativeResponseException;
import org.jsmpp.extra.ResponseTimeoutException;
import org.jsmpp.session.SMPPSession;
import org.jsmpp.session.SubmitSmResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.concurrent.locks.ReentrantLock;

@Component
public class SmppClient {
    private static final Logger log = LoggerFactory.getLogger(SmppClient.class);

    private final SmppSessionManager sessionManager;
    private final SmppProperties props;
    private final ReentrantLock sessionLock = new ReentrantLock(true);

    public SmppClient(SmppSessionManager sessionManager, SmppProperties props) {
        this.sessionManager = sessionManager;
        this.props = props;
    }

    public SmppResult submit(String sourceAddress, String destinationAddress, String message) {
        SMPPSession session = sessionManager.getSession();
        if (session == null || !session.getSessionState().isBound()) {
            return SmppResult.failure(null, "SMPP session is not bound");
        }

        sessionLock.lock();
        try {
            log.debug("submit_sm src={} dst={} len={}", sourceAddress, destinationAddress, message.length());
            SubmitSmResult result = session.submitShortMessage(
                    "CTM",
                    TypeOfNumber.UNKNOWN,
                    NumberingPlanIndicator.UNKNOWN,
                    sourceAddress,
                    TypeOfNumber.INTERNATIONAL,
                    NumberingPlanIndicator.ISDN,
                    destinationAddress,
                    new ESMClass(),
                    (byte) 0,
                    (byte) 1,
                    null,
                    null,
                    new RegisteredDelivery(SMSCDeliveryReceipt.DEFAULT),
                    (byte) 0,
                    new GeneralDataCoding(Alphabet.ALPHA_DEFAULT, null, false),
                    (byte) 0,
                    message.getBytes()
            );
            log.info("submit_sm accepted smppMessageId={} OptionalParams={}", result.getMessageId(), result.getOptionalParameters());
            return SmppResult.success(result.getMessageId(), 0);
        } catch (PDUException e) {
            log.warn("submit_sm PDU error: {}", e.getMessage());
            return SmppResult.failure(null, "PDU error: " + e.getMessage());
        } catch (ResponseTimeoutException e) {
            log.warn("submit_sm timeout after {} ms", props.getSubmitTimeoutMs());
            return SmppResult.failure(null, "SMPP timeout after " + props.getSubmitTimeoutMs() + " ms");
        } catch (InvalidResponseException e) {
            log.warn("submit_sm invalid response: {}", e.getMessage());
            return SmppResult.failure(null, "Invalid response: " + e.getMessage());
        } catch (NegativeResponseException e) {
            log.warn("submit_sm negative response: {}", e.getMessage());
            return SmppResult.failure(null, "Negative response: " + e.getMessage());
        } catch (IOException e) {
            log.warn("submit_sm IO error: {}", e.getMessage());
            return SmppResult.failure(null, "IO error: " + e.getMessage());
        } finally {
            sessionLock.unlock();
        }
    }
}
