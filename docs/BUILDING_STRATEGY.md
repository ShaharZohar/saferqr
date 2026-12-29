# SaferQR Building & Verification Strategy

## Local Build & Unit Tests

```bash
./gradlew testDebugUnitTest assembleDebug
```

## Test Coverage

- `PayloadParserTest` — URL query params & tracker stripping, restaurant menu auto-categorization, escaped Wi-Fi payloads, vCard parsing, and GS1 check-digit validation.
- `SecurityAnalyzerTest` — Low/Caution/High risk classification across clean HTTPS, shorteners, dangerous schemes, Punycode, embedded credentials, direct IP hosts, Open/WEP Wi-Fi, and HTTPS redirect downgrades.
- `RedirectUnrollerTest` — OkHttp `MockWebServer` tests for multi-hop redirects, `HEAD` 405 -> `GET` fallback, SSRF private-address blocking, and max-hop loop protection.
