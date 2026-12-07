package edu.cse444.threadtrace.passport.proxy;

import edu.cse444.threadtrace.passport.builder.PassportDocument;

/**
 * Proxy Pattern interface (C8 / FR8 / QA3): Mediates audience-restricted access to Passports.
 */
public interface PassportAccessPort {
    record PassportPayload(PassportDocument document, String etag, boolean servedFromCache) {}

    PassportPayload getPublicPassport(String passportCode, Integer version);
    PassportPayload getAudienceScopedPassport(String passportCode, Integer version);
}
