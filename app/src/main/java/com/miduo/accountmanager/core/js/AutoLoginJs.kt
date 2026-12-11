package com.miduo.accountmanager.core.js

import android.webkit.WebView

/**
 * 邮箱 + 密码自动登录。
 *
 * 小米/MiMo 登录页改版频繁，这里做成「尽力而为」：
 * 能找到表单就填，找不到就什么都不做，交回给用户手动操作。
 * 遇到验证码时不会自动提交，由验证码流程接管。
 */
object AutoLoginJs {

    /**
     * @param email 登录邮箱/账号
     * @param password 密码（已做 JS 转义）
     * @param submit 是否自动点击提交。出现验证码时调用方应传 false
     */
    fun build(email: String, password: String, submit: Boolean): String {
        val e = escape(email)
        val p = escape(password)
        val doSubmit = if (submit) "1" else "0"
        return """
            (function() {
              try {
                var emailSel = [
                  'input[type="email"]',
                  'input[name="account"]',
                  'input[name="email"]',
                  'input[name="user"]',
                  'input[id="email"]',
                  'input[placeholder*="邮箱"]',
                  'input[placeholder*="账号"]'
                ];
                var pwdSel = [
                  'input[type="password"]',
                  'input[name="password"]',
                  'input[id="password"]'
                ];
                function find(sels) {
                  for (var i = 0; i < sels.length; i++) {
                    var el = document.querySelector(sels[i]);
                    if (el && el.offsetParent !== null) return el;
                  }
                  return null;
                }
                function setValue(el, v) {
                  var proto = Object.getPrototypeOf(el);
                  var desc = Object.getOwnPropertyDescriptor(proto, 'value');
                  if (desc && desc.set) { desc.set.call(el, v); }
                  else { el.value = v; }
                  el.dispatchEvent(new Event('input', { bubbles: true }));
                  el.dispatchEvent(new Event('change', { bubbles: true }));
                }

                var emailEl = find(emailSel);
                var pwdEl = find(pwdSel);
                if (!emailEl) { return 'no-email-field'; }
                setValue(emailEl, "$e");
                if (pwdEl) { setValue(pwdEl, "$p"); }

                // 页面出现验证码输入时，不自动提交
                var captcha = document.querySelector(
                  'input[name*="captcha"], input[id*="captcha"], input[placeholder*="验证码"]'
                );
                if (captcha) { return 'need-captcha'; }

                if ($doSubmit === 1) {
                  var btn = document.querySelector(
                    'button[type="submit"], .login-btn, .btn-login, input[type="submit"]'
                  );
                  if (btn) { btn.click(); return 'submitted'; }
                  return 'no-submit-btn';
                }
                return 'filled';
              } catch (err) { return 'error'; }
            })();
        """.trimIndent()
    }

    /** 检测当前页面是否处于「需要输入验证码」状态 */
    fun buildCaptchaDetect(): String = """
        (function() {
          try {
            var el = document.querySelector(
              'input[name*="captcha"], input[id*="captcha"], input[placeholder*="验证码"], input[placeholder*="校验码"]'
            );
            if (!el) return 'none';
            var visible = el.offsetParent !== null || el.getClientRects().length > 0;
            return visible ? 'visible' : 'none';
          } catch (e) { return 'none'; }
        })();
    """.trimIndent()

    fun fill(webView: WebView, email: String, password: String, submit: Boolean) {
        webView.evaluateJavascript(build(email, password, submit)) { }
    }

    private fun escape(value: String): String = value
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("'", "\\'")
        .replace("\n", "\\n")
        .replace("\r", "")
}
