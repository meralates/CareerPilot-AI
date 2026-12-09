package com.careerpilot.job.fetch;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * Tek bir HTTP GET'i, ÖNCEDEN DOĞRULANMIŞ adreslere bağlanarak yapar (DNS yeniden çözümlenmez — DNS rebinding
 * korumasının temeli). Yönlendirme izlemez, sıkıştırma istemez.
 */
interface PageTransport {

    /** {@code headers} anahtarları küçük harftir; gövde en fazla {@code maxBytes} bayttır. */
    record RawResponse(int status, Map<String, String> headers, byte[] body) {
    }

    RawResponse get(URI uri, List<InetAddress> pinnedAddresses, int maxBytes) throws IOException;
}
