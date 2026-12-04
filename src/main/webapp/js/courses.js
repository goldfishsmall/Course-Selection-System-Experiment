(() => {
    const statusBanner = document.getElementById('course-status');
    const tableRegion = document.getElementById('table-region');
    const tbody = document.getElementById('courses-tbody');
    const refreshBtn = document.getElementById('refresh-btn');

    let redirectTimer = null;

    function setStatus(message, variant, actionLink = null) {
        statusBanner.textContent = '';
        const textSpan = document.createElement('span');
        textSpan.textContent = message;
        statusBanner.appendChild(textSpan);

        if (actionLink) {
            const link = document.createElement('a');
            link.href = actionLink.href;
            link.className = 'btn btn-secondary';
            link.textContent = actionLink.label;
            statusBanner.appendChild(link);
        }

        statusBanner.classList.remove('is-info', 'is-error', 'is-empty');
        statusBanner.classList.add(variant);
        statusBanner.hidden = false;
    }

    function hideStatus() {
        statusBanner.hidden = true;
        statusBanner.textContent = '';
    }

    function clearTable() {
        tbody.textContent = '';
        tableRegion.hidden = true;
    }

    function renderCourses(courses) {
        tbody.textContent = '';

        for (const course of courses) {
            const tr = document.createElement('tr');

            const idTh = document.createElement('th');
            idTh.scope = 'row';
            idTh.textContent = String(course.courseId ?? '');
            tr.appendChild(idTh);

            const nameTd = document.createElement('td');
            nameTd.textContent = String(course.courseName ?? '');
            tr.appendChild(nameTd);

            const teacherTd = document.createElement('td');
            teacherTd.textContent = String(course.teacherName ?? '');
            tr.appendChild(teacherTd);

            const creditsTd = document.createElement('td');
            creditsTd.className = 'num-col';
            creditsTd.textContent = String(course.credits ?? '');
            tr.appendChild(creditsTd);

            const capacityTd = document.createElement('td');
            capacityTd.className = 'num-col';
            capacityTd.textContent = String(course.capacity ?? '');
            tr.appendChild(capacityTd);

            const remainingTd = document.createElement('td');
            remainingTd.className = 'num-col';
            const badge = document.createElement('span');
            badge.className = 'badge-remaining';
            badge.textContent = String(course.remaining ?? '');
            remainingTd.appendChild(badge);
            tr.appendChild(remainingTd);

            tbody.appendChild(tr);
        }

        tableRegion.hidden = false;
    }

    async function loadCourses() {
        if (redirectTimer !== null) {
            clearTimeout(redirectTimer);
            redirectTimer = null;
        }

        refreshBtn.disabled = true;
        setStatus('正在加载可选课程...', 'is-info');

        try {
            const response = await fetch('./api/courses', {
                method: 'GET',
                credentials: 'same-origin'
            });

            let result = null;
            try {
                result = await response.json();
            } catch (parseErr) {
                result = null;
            }

            if (response.status === 401 || (result && result.code === 'UNAUTHORIZED')) {
                clearTable();
                const prompt = (result && typeof result.message === 'string' && result.message)
                    ? `${result.message}，未登录或会话已失效，即将返回登录页面...`
                    : '未登录或会话已失效，请重新登录，即将返回登录页面...';
                setStatus(prompt, 'is-error', { href: './index.html', label: '立即去登录' });
                redirectTimer = setTimeout(() => {
                    window.location.replace('./index.html');
                }, 1500);
                return;
            }

            if (response.ok && result && result.code === 'SUCCESS' && Array.isArray(result.data)) {
                if (result.data.length === 0) {
                    clearTable();
                    setStatus('暂无可选课程', 'is-empty');
                    return;
                }
                hideStatus();
                renderCourses(result.data);
                return;
            }

            clearTable();
            const errText = (result && typeof result.message === 'string' && result.message)
                ? result.message
                : '获取课程列表失败，请稍后重试。';
            setStatus(errText, 'is-error');
        } catch (networkErr) {
            clearTable();
            setStatus('网络异常或服务器暂时不可用，请检查连接后重试。', 'is-error');
        } finally {
            refreshBtn.disabled = false;
        }
    }

    refreshBtn.addEventListener('click', loadCourses);
    document.addEventListener('DOMContentLoaded', loadCourses);
})();
