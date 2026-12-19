package com.miyoushe.watch;

import android.app.Activity;
import android.app.Dialog;
import android.os.Looper;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** 发帖遇到 1034 时复用内置 GT3 窗口，换取 x-rpc-challenge/validate/seccode 请求头。 */
public final class BbsVerify {
    private BbsVerify() {}

    /** 必须在后台线程调用；成功返回可注入的极验头，取消或失败返回 null。 */
    public static Map<String, String> solveBlocking(Activity activity) {
        if (activity == null || Looper.myLooper() == Looper.getMainLooper()) return null;
        String gt, challenge;
        boolean newCaptcha;
        try {
            Http.Resp r = Api.geetestChallenge();
            if (r.code != 0 || r.data == null) return null;
            gt = r.data.optString("gt", "");
            challenge = r.data.optString("challenge", "");
            newCaptcha = r.data.optInt("new_captcha", 1) != 0;
            if (gt.isEmpty() || challenge.isEmpty()) return null;
        } catch (Exception e) {
            return null;
        }
        final CountDownLatch done = new CountDownLatch(1);
        final AtomicReference<Map<String, String>> result = new AtomicReference<>();
        final boolean venus = Auth.isVenus();
        Ui.ui(() -> {
            Dialog dialog = GeetestDialog.show(activity, gt, challenge, newCaptcha, validateJson -> {
                if (validateJson == null) {
                    done.countDown();
                    return;
                }
                new Thread(() -> {
                    Auth.bindVenus(venus);
                    try {
                        JSONObject v = new JSONObject(validateJson);
                        String validate = v.optString("geetest_validate", "");
                        String ch = v.optString("geetest_challenge", challenge);
                        if (validate.isEmpty() || ch.isEmpty()) return;
                        Http.Resp vr = Api.geetestVerify(ch, validate);
                        String newChallenge = vr.data == null ? "" : vr.data.optString("challenge", "");
                        if (vr.code != 0 || newChallenge.isEmpty()) return;
                        Map<String, String> h = new HashMap<>();
                        h.put("x-rpc-challenge", newChallenge);
                        h.put("x-rpc-validate", validate);
                        h.put("x-rpc-seccode", validate + "|jordan");
                        result.set(h);
                    } catch (Exception ignored) {
                    } finally {
                        Auth.unbind();
                        done.countDown();
                    }
                }, "bbs-verify").start();
            });
            if (dialog == null) done.countDown();
        });
        try {
            done.await(150, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
        }
        return result.get();
    }
}
