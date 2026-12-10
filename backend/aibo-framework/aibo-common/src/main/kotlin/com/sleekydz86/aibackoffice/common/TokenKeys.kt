package com.sleekydz86.aibackoffice.common

object TokenKeys {
    private const val PREFIX = "aibo:auth"

    fun revokedToken(tokenId: String) = "$PREFIX:revoked:$tokenId"

    fun permissionVersion(userId: String) = "$PREFIX:perm-version:$userId"
}
