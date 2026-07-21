(function () {
    const uploadForm = document.getElementById("uploadForm");
    const quizForm = document.getElementById("quizForm");
    const resultsDiv = document.getElementById("results");
    if (uploadForm) initUpload();
    if (quizForm) initQuiz();
    if (resultsDiv) initResults();

    function initUpload() {
        const statusEl = document.getElementById("status");
        uploadForm.addEventListener("submit", async function (e) {
            e.preventDefault();
            statusEl.textContent = "Generating quiz, please wait...";
            const fileInput = document.getElementById("file");
            if (!fileInput.files.length) { statusEl.textContent = "Please choose a file."; return; }
            const fd = new FormData();
            fd.append("file", fileInput.files[0]);
            fd.append("difficulty", document.getElementById("difficulty").value);
            fd.append("count", document.getElementById("count").value);
            try {
                const res = await fetch("/api/quiz", { method: "POST", body: fd });
                const data = await res.json();
                if (data.error) { statusEl.textContent = data.error; return; }
                sessionStorage.setItem("quizId", data.quizId);
                sessionStorage.setItem("questions", JSON.stringify(data.questions));
                window.location.href = "quiz.html";
            } catch (err) { statusEl.textContent = "Network error: " + err.message; }
        });
    }

    function initQuiz() {
        const statusEl = document.getElementById("status");
        const quizId = sessionStorage.getItem("quizId");
        const questions = JSON.parse(sessionStorage.getItem("questions"));
        document.getElementById("questions").innerHTML = questions.map(function (q, i) {
            const opts = (q.options || []).map(function (opt) {
                return '<label class="option"><input type="radio" name="q' + i + '" value="' + opt + '">' + opt + '</label>';
            }).join("");
            return '<div class="question"><div>Q' + (i + 1) + '. ' + q.question + '</div>' + opts + '</div>';
        }).join("");
        quizForm.addEventListener("submit", async function (e) {
            e.preventDefault();
            statusEl.textContent = "Grading...";
            const answers = questions.map(function (_, i) {
                const c = document.querySelector('input[name="q' + i + '"]:checked');
                return c ? c.value : "";
            });
            try {
                const res = await fetch("/api/quiz/" + quizId + "/submit", {
                    method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(answers)
                });
                const data = await res.json();
                if (data.error) { statusEl.textContent = data.error; return; }
                sessionStorage.setItem("quizResult", JSON.stringify(data));
                window.location.href = "result.html";
            } catch (err) { statusEl.textContent = "Network error: " + err.message; }
        });
    }

    function initResults() {
        const data = JSON.parse(sessionStorage.getItem("quizResult"));
        document.getElementById("scoreBox").textContent =
            "Score: " + data.score + "%  (" + data.correctCount + " / " + data.totalCount + " correct)";
        resultsDiv.innerHTML = data.results.map(function (r, i) {
            const cls = r.correct ? "correct-answer" : "wrong-answer";
            const right = r.correct ? "" : '<div class="correct-answer">Correct answer: ' + r.correctAnswer + '</div>';
            return '<div class="result-item ' + (r.correct ? "correct" : "incorrect") + '">' +
                '<div>Q' + (i + 1) + '. ' + r.question + '</div>' +
                '<div class="' + cls + '">Your answer: ' + (r.userAnswer || "(no answer)") + '</div>' +
                right + '</div>';
        }).join("");
    }
})();