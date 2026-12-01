package gg.playit.https;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.Signature;

/** Builds a PKCS#10 certificate request for one domain, signed with a P-256 key. */
public final class CertificateRequest {
    private static final byte[] OID_EXTENSION_REQUEST = {0x06, 0x09, 0x2a, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xf7, 0x0d, 0x01, 0x09, 0x0e};
    private static final byte[] OID_SUBJECT_ALT_NAME = {0x06, 0x03, 0x55, 0x1d, 0x11};
    private static final byte[] OID_ECDSA_WITH_SHA256 = {0x06, 0x08, 0x2a, (byte) 0x86, 0x48, (byte) 0xce, 0x3d, 0x04, 0x03, 0x02};

    private static final int SEQUENCE = 0x30;
    private static final int SET = 0x31;
    private static final int OCTET_STRING = 0x04;
    private static final int BIT_STRING = 0x03;

    private CertificateRequest() {}

    public static byte[] create(String domain, KeyPair key) throws GeneralSecurityException {
        byte[] names = der(SEQUENCE, der(0x82, domain.getBytes(StandardCharsets.US_ASCII)));
        byte[] extension = der(SEQUENCE, OID_SUBJECT_ALT_NAME, der(OCTET_STRING, names));
        byte[] attribute = der(SEQUENCE, OID_EXTENSION_REQUEST, der(SET, der(SEQUENCE, extension)));

        byte[] info = der(SEQUENCE,
                new byte[]{0x02, 0x01, 0x00},
                der(SEQUENCE),
                key.getPublic().getEncoded(),
                der(0xa0, attribute)
        );

        var signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(key.getPrivate());
        signer.update(info);

        return der(SEQUENCE, info, der(SEQUENCE, OID_ECDSA_WITH_SHA256), der(BIT_STRING, new byte[]{0}, signer.sign()));
    }

    private static byte[] der(int tag, byte[]... parts) {
        int length = 0;
        for (var part : parts) {
            length += part.length;
        }

        var out = new ByteArrayOutputStream();
        out.write(tag);
        if (length < 0x80) {
            out.write(length);
        } else if (length < 0x100) {
            out.write(0x81);
            out.write(length);
        } else {
            out.write(0x82);
            out.write(length >> 8);
            out.write(length);
        }
        for (var part : parts) {
            out.writeBytes(part);
        }
        return out.toByteArray();
    }
}
