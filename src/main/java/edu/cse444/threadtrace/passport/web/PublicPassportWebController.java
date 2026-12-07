package edu.cse444.threadtrace.passport.web;

import edu.cse444.threadtrace.passport.proxy.PassportAccessPort;
import edu.cse444.threadtrace.passport.service.QrCodeService;
import edu.cse444.threadtrace.shared.config.ThreadTraceProperties;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.concurrent.TimeUnit;

/**
 * FR7 & QA4: Server-rendered mobile-first Thymeleaf Public Digital Product Passport & QR code endpoints.
 * Sets HTTP Cache-Control and ETag headers; served from Redis cache even when PostgreSQL is offline.
 */
@Controller
@RequestMapping("/passports")
public class PublicPassportWebController {

    private final PassportAccessPort passportProxy;
    private final QrCodeService qrCodeService;
    private final ThreadTraceProperties properties;

    public PublicPassportWebController(PassportAccessPort passportProxy,
                                       QrCodeService qrCodeService,
                                       ThreadTraceProperties properties) {
        this.passportProxy = passportProxy;
        this.qrCodeService = qrCodeService;
        this.properties = properties;
    }

    @GetMapping("/{passportCode}")
    public String renderPublicPassport(@PathVariable String passportCode,
                                       @RequestParam(required = false) Integer version,
                                       Model model,
                                       HttpServletResponse response) {
        PassportAccessPort.PassportPayload payload = passportProxy.getPublicPassport(passportCode, version);
        response.setHeader("ETag", "\"" + payload.etag() + "\"");
        response.setHeader("Cache-Control", "public, max-age=300");
        response.setHeader("X-ThreadTrace-Cache", payload.servedFromCache() ? "HIT" : "MISS");

        model.addAttribute("passport", payload.document());
        model.addAttribute("servedFromCache", payload.servedFromCache());
        model.addAttribute("qrUrl", "/passports/" + passportCode + "/qr.png");
        model.addAttribute("jsonUrl", "/api/v1/public/passports/" + passportCode);
        return "passport";
    }

    @GetMapping(value = "/{passportCode}/qr.png", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> qrCode(@PathVariable String passportCode) {
        String url = properties.passport().publicBaseUrl() + "/passports/" + passportCode;
        byte[] png = qrCodeService.generatePng(url, 240);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(24, TimeUnit.HOURS).cachePublic())
                .contentType(MediaType.IMAGE_PNG)
                .body(png);
    }
}
