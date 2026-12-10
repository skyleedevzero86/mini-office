package com.sleekydz86.contentmeta.operation.infrastructure;

import com.sleekydz86.contentmeta.global.procedure.ProcedureCall;

public class OperatorTokenCudCall extends ProcedureCall {

    private final String operation;
    private final String worker;
    private final String workip;
    private final Long tokenId;
    private final String tokenHash;
    private final String tokenHint;
    private final String holderName;
    private final String memo;
    private final Integer validDays;
    private Long outTokenId;

    private OperatorTokenCudCall(String operation, String worker, String workip, Long tokenId, String tokenHash,
                                 String tokenHint, String holderName, String memo, Integer validDays) {
        super("sp_operator_token_cud");
        this.operation = operation;
        this.worker = worker;
        this.workip = workip;
        this.tokenId = tokenId;
        this.tokenHash = tokenHash;
        this.tokenHint = tokenHint;
        this.holderName = holderName;
        this.memo = memo;
        this.validDays = validDays;
    }

    public static OperatorTokenCudCall issue(String worker, String workip, String tokenHash, String tokenHint,
                                             String holderName, String memo, int validDays) {
        return new OperatorTokenCudCall("C", worker, workip, null, tokenHash, tokenHint, holderName, memo, validDays);
    }

    public static OperatorTokenCudCall revoke(String worker, String workip, long tokenId) {
        return new OperatorTokenCudCall("D", worker, workip, tokenId, null, null, null, null, null);
    }

    public String getOperation() {
        return operation;
    }

    public String getWorker() {
        return worker;
    }

    public String getWorkip() {
        return workip;
    }

    public Long getTokenId() {
        return tokenId;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public String getTokenHint() {
        return tokenHint;
    }

    public String getHolderName() {
        return holderName;
    }

    public String getMemo() {
        return memo;
    }

    public Integer getValidDays() {
        return validDays;
    }

    public Long getOutTokenId() {
        return outTokenId;
    }

    public void setOutTokenId(Long outTokenId) {
        this.outTokenId = outTokenId;
    }
}
