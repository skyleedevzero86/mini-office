package com.sleekydz86.contentmeta.operation.application;

import com.sleekydz86.contentmeta.global.error.BusinessException;
import com.sleekydz86.contentmeta.global.error.ErrorCode;
import com.sleekydz86.contentmeta.global.procedure.Worker;
import com.sleekydz86.contentmeta.global.procedure.WorkerContext;
import com.sleekydz86.contentmeta.global.web.PageResponse;
import com.sleekydz86.contentmeta.operation.infrastructure.OperatorTokenCudCall;
import com.sleekydz86.contentmeta.operation.infrastructure.OperatorTokenMapper;
import com.sleekydz86.contentmeta.operation.infrastructure.OperatorTokenRow;
import com.sleekydz86.contentmeta.operation.infrastructure.OperatorTokenStatusCount;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OperatorTokenService {

    public static final String TOKEN_PREFIX = "cmt_";

    private static final Logger log = LoggerFactory.getLogger(OperatorTokenService.class);
    private static final Set<String> STATUSES = Set.of("UNUSED", "IN_USE", "ENDED", "EXPIRED", "REVOKED");
    private static final int TOKEN_BYTES = 32;
    private static final int MAX_KEYWORD = 100;
    private static final int MAX_SIZE = 100;
    private static final int DEFAULT_DAYS = 30;

    private final OperatorTokenMapper mapper;
    private final SecureRandom random = new SecureRandom();

    public OperatorTokenService(OperatorTokenMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional
    public IssuedToken issue(IssueCommand command) {
        if (command == null || command.holderName() == null || command.holderName().isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "받는 사람을 적어 주세요.");
        }
        int days = command.validDays() == null ? DEFAULT_DAYS : command.validDays();
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        String token = TOKEN_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String hint = token.substring(token.length() - 4);
        Worker worker = WorkerContext.current();
        OperatorTokenCudCall call = OperatorTokenCudCall.issue(worker.name(), worker.ip(), hash(token), hint,
                command.holderName().trim(), command.memo(), days);
        mapper.callOperatorTokenCud(call);
        call.verify();
        log.info("운영 토큰을 발급했습니다. 토큰 번호={} 받는 사람={} 발급한 사람={}", call.getOutTokenId(), command.holderName().trim(), worker.name());
        return new IssuedToken(call.getOutTokenId(), token, hint, command.holderName().trim(), LocalDateTime.now().plusDays(days));
    }

    @Transactional
    public void revoke(long tokenId) {
        Worker worker = WorkerContext.current();
        OperatorTokenCudCall call = OperatorTokenCudCall.revoke(worker.name(), worker.ip(), tokenId);
        mapper.callOperatorTokenCud(call);
        call.verify();
        log.info("운영 토큰을 폐기했습니다. 토큰 번호={} 폐기한 사람={}", tokenId, worker.name());
    }

    @Transactional(readOnly = true)
    public PageResponse<OperatorTokenRow> list(String status, String keyword, int page, int size) {
        String state = status == null || status.isBlank() ? null : status.trim().toUpperCase();
        if (state != null && !STATUSES.contains(state)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "상태는 UNUSED, IN_USE, ENDED, EXPIRED, REVOKED 중 하나여야 합니다.");
        }
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        String pattern = likePattern(keyword);
        List<OperatorTokenRow> rows = mapper.findTokens(state, pattern, safePage * safeSize, safeSize);
        return PageResponse.of(rows, safePage, safeSize, mapper.countTokens(state, pattern));
    }

    @Transactional(readOnly = true)
    public Map<String, Long> summary() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String state : List.of("UNUSED", "IN_USE", "EXPIRED", "REVOKED")) {
            counts.put(state, 0L);
        }
        for (OperatorTokenStatusCount row : mapper.countByStatus()) {
            counts.put(row.status(), row.cnt());
        }
        return counts;
    }

    @Transactional
    public boolean authenticate(String given) {
        if (given == null || !given.startsWith(TOKEN_PREFIX)) {
            return false;
        }
        Long tokenId = mapper.findUsableTokenId(hash(given));
        if (tokenId == null) {
            return false;
        }
        mapper.touch(tokenId);
        return true;
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 을 쓸 수 없습니다.", exception);
        }
    }

    static String likePattern(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String trimmed = keyword.trim();
        String limited = trimmed.length() > MAX_KEYWORD ? trimmed.substring(0, MAX_KEYWORD) : trimmed;
        return "%" + limited.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    public record IssueCommand(String holderName, String memo, Integer validDays) {
    }

    public record IssuedToken(Long tokenId, String token, String tokenHint, String holderName, LocalDateTime expiresAt) {
    }
}
