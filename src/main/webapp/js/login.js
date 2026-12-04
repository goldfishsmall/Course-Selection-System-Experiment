(() => {
    const form = document.getElementById('login-form');
    const studentIdInput = document.getElementById('studentId');
    const passwordInput = document.getElementById('password');
    const togglePasswordBtn = document.getElementById('toggle-password');
    const submitBtn = document.getElementById('submit-btn');
    const statusBanner = document.getElementById('form-status');

    const announcer = document.createElement('div');
    announcer.setAttribute('aria-live', 'polite');
    announcer.classList.add('visually-hidden');
    document.body.append(announcer);

    const dirtyState = new WeakMap();
    const supportsUserInvalid = CSS.supports('selector(:user-invalid)');
    let announceTimer;

    function linkError(input, shown) {
        const errorId = input.dataset.error;
        if (!errorId) return;
        const ids = (input.getAttribute('aria-describedby') || '')
            .split(/\s+/)
            .filter((id) => id && id !== errorId);
        if (shown) {
            ids.push(errorId);
        }
        if (ids.length > 0) {
            input.setAttribute('aria-describedby', ids.join(' '));
        } else {
            input.removeAttribute('aria-describedby');
        }
    }

    function isFieldValid(input) {
        return typeof input.value === 'string' && input.value.trim().length > 0;
    }

    function setFieldValidity(input, showInvalid, announce = false) {
        const fieldWrapper = input.closest('.field');
        const valid = isFieldValid(input);

        if (!valid && showInvalid) {
            if (!supportsUserInvalid) {
                input.classList.add('user-invalid-fallback');
                input.classList.remove('user-valid-fallback');
            }
            if (fieldWrapper) {
                fieldWrapper.classList.add('has-error');
            }
            input.setAttribute('aria-invalid', 'true');
            linkError(input, true);

            if (announce) {
                const errorEl = document.getElementById(input.dataset.error);
                if (errorEl) {
                    clearTimeout(announceTimer);
                    announcer.textContent = '';
                    announceTimer = setTimeout(() => {
                        announcer.textContent = errorEl.textContent.trim();
                    }, 300);
                }
            }
        } else {
            if (!supportsUserInvalid) {
                input.classList.remove('user-invalid-fallback');
                input.classList.toggle('user-valid-fallback', valid && showInvalid);
            }
            if (fieldWrapper) {
                fieldWrapper.classList.remove('has-error');
            }
            input.setAttribute('aria-invalid', 'false');
            linkError(input, false);
        }
        return valid;
    }

    function showStatus(message, isError = true) {
        statusBanner.textContent = message;
        statusBanner.classList.remove('is-error', 'is-info');
        statusBanner.classList.add(isError ? 'is-error' : 'is-info');
        statusBanner.hidden = false;
    }

    function clearStatus() {
        statusBanner.hidden = true;
        statusBanner.textContent = '';
        statusBanner.classList.remove('is-error', 'is-info');
    }

    [studentIdInput, passwordInput].forEach((input) => {
        input.addEventListener('input', () => {
            const state = dirtyState.get(input) || { interacted: false, blurred: false };
            state.interacted = true;
            dirtyState.set(input, state);

            // 仅在输入恢复合法时清除已有错误，避免输入过程中提前报错
            if (isFieldValid(input)) {
                setFieldValidity(input, false);
            }
            clearStatus();
        });

        input.addEventListener('blur', () => {
            const state = dirtyState.get(input) || { interacted: false, blurred: false };
            state.blurred = true;
            dirtyState.set(input, state);

            if (state.interacted) {
                setFieldValidity(input, true, true);
            }
        });
    });

    togglePasswordBtn.addEventListener('click', () => {
        const showing = passwordInput.type === 'text';
        passwordInput.type = showing ? 'password' : 'text';
        togglePasswordBtn.setAttribute('aria-pressed', String(!showing));
        togglePasswordBtn.setAttribute('aria-label', showing ? '显示密码' : '隐藏密码');
        togglePasswordBtn.textContent = showing ? '显示' : '隐藏';
    });

    form.addEventListener('submit', async (event) => {
        event.preventDefault();
        clearStatus();

        const studentIdOk = setFieldValidity(studentIdInput, true, false);
        const passwordOk = setFieldValidity(passwordInput, true, false);
        if (!studentIdOk || !passwordOk) {
            showStatus('请输入学号和密码后再登录。', true);
            const firstInvalid = !studentIdOk ? studentIdInput : passwordInput;
            firstInvalid.focus();
            return;
        }

        // 按原始字符串发送，不做 trim 或大小写转换
        const studentId = studentIdInput.value;
        const password = passwordInput.value;

        submitBtn.disabled = true;
        submitBtn.textContent = '登录中...';

        try {
            const response = await fetch('./api/login', {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8'
                },
                body: new URLSearchParams({ studentId, password }),
                credentials: 'same-origin'
            });

            let result = null;
            try {
                result = await response.json();
            } catch (parseErr) {
                result = null;
            }

            if (response.ok && result && result.code === 'SUCCESS') {
                showStatus('登录成功，正在跳转到课程列表...', false);
                window.location.href = './courses.html';
                return;
            }

            const errorMsg = (result && typeof result.message === 'string' && result.message)
                ? result.message
                : '登录失败，请检查学号和密码后重试。';
            showStatus(errorMsg, true);
        } catch (networkErr) {
            showStatus('网络异常或服务器暂时不可用，请稍后重试。', true);
        } finally {
            submitBtn.disabled = false;
            submitBtn.textContent = '登录';
        }
    });
})();
