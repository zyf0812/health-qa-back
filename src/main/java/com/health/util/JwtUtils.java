package com.health.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;

import java.util.Date;
import java.util.Map;

public class JwtUtils {

    private static final String JWT_SECRET_KEY = "U0ZVRw==";    // 密钥
    private static final long JWT_EXPIRE_TIME = 1000 * 60 * 60 * 2;    // 令牌有效期


    /**
     * 生成jwt令牌
     *
     */
    public static String createJwt(Map<String, Object> claims) {
        return Jwts.builder()   // 创建jwt令牌
                .signWith(SignatureAlgorithm.HS256, JWT_SECRET_KEY)   // 秘钥和签名算法
                .setClaims(claims)    // 自定义属性
                .setExpiration(new Date(System.currentTimeMillis() + JWT_EXPIRE_TIME))  // 令牌有效期
                .compact();
    }


    /**
     * 解析jwt令牌
     *
     */
    public static Claims parseJwt(String jwt) {
        return Jwts.parser()    // 解析jwt令牌
                .setSigningKey(JWT_SECRET_KEY)      // 秘钥
                .parseClaimsJws(jwt)    // 解析令牌
                .getBody(); // 获取自定义属性
    }
}
