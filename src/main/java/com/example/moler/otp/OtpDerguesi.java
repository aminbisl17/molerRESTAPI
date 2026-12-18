package com.example.moler.otp;

/** Sends a one-time code to a phone number. Implemented with Sent.dm (SentDmOtpDerguesi); mocked in tests. */
public interface OtpDerguesi {

    /**
     * @param numriTelefonit number in E.164 form, e.g. +38345123456
     * @param kodi           the plain code (6 digits)
     * @throws com.example.moler.exception.DergimiDeshtoiException when it can't be sent
     */
    void dergo(String numriTelefonit, String kodi);
}
