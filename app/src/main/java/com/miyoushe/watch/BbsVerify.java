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

/** 发帖遇到 1034 时优先走可选验证扩展包，失败再复用内置 GT3 窗口，换取 x-rpc-* 请求头。 */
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
        final boolean venus = Auth.isVenus();

        // 先交给可选验证扩展包自动求解；未安装 / 未配置 / 求解失败再回退内置手动窗口。
        String solved = CaptchaExt.solveBlocking(activity, gt, challenge, newCaptcha);
        if (solved != null) {
            Map<String, String> h = exchange(solved, venus);
            if (h != null) return h;
        }

        final CountDownLatch done = new CountDownLatch(1);
        final AtomicReference<Map<String, String>> result = new AtomicReference<>();
        Ui.ui(() -> {
            Dialog dialog = GeetestDialog.show(activity, gt, challenge, newCaptcha, validateJson -> {
                if (validateJson == null) {
                    done.countDown();
                    return;
                }
                result.set(exchange(validateJson, venus));
                done.countDown();
            });
            if (dialog == null) done.countDown();
        });
        try {
            done.await(150, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
        }
        return result.get();
    }

    private static Map<String, String> exchange(String validateJson, boolean venus) {
        try {
            Auth.bindVenus(venus);
            try {
                JSONObject v = new JSONObject(validateJson);
                String validate = v.optString("geetest_validate", "");
                String ch = v.optString("geetest_challenge", "");
                if (validate.isEmpty() || ch.isEmpty()) return null;
                Http.Resp vr = Api.geetestVerify(ch, validate);
                String newChallenge = vr.data == null ? "" : vr.data.optString("challenge", "");
                if (vr.code != 0 || newChallenge.isEmpty()) return null;
                Map<String, String> h = new HashMap<>();
                h.put("x-rpc-challenge", newChallenge);
                h.put("x-rpc-validate", validate);
                h.put("x-rpc-seccode", validate + "|jordan");
                return h;
            } finally {
                Auth.unbind();
            }
        } catch (Exception ignored) {
            return null;
        }
    }
}
