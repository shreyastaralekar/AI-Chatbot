// ==========================================
// speechRecognition.js
// Speech-to-Text
// ==========================================

let recognition = null;

let isListening = false;

let recognitionLanguage = "en-US";

// ==========================================
// Initialize
// ==========================================

function initializeSpeechRecognition() {

    const SpeechRecognition =
        window.SpeechRecognition ||
        window.webkitSpeechRecognition;

    if (!SpeechRecognition) {

        console.warn("Speech Recognition not supported.");

        return;

    }

    const savedLanguage =
        localStorage.getItem("speechLanguage");

    if (savedLanguage) {

        recognitionLanguage = savedLanguage;

    }

    recognition = new SpeechRecognition();

    recognition.lang = recognitionLanguage;

    recognition.continuous = false;

    recognition.interimResults = true;

    recognition.maxAlternatives = 1;

    // ==========================
    // Recognition Started
    // ==========================

    recognition.onstart = () => {

        isListening = true;

        if (window.setVoiceState && window.VoiceState) {

            setVoiceState(VoiceState.LISTENING);

        }

        document.dispatchEvent(
            new CustomEvent("speech-recognition-start")
        );

        const mic =
            document.getElementById("micButton");

        if (mic) {

            mic.classList.add("listening");

            mic.innerHTML = "🔴";

        }

    };

    // ==========================
    // Recognition Result
    // ==========================

    recognition.onresult = (event) => {

        let transcript = "";

        for (
            let i = event.resultIndex;
            i < event.results.length;
            i++
        ) {

            transcript +=
                event.results[i][0].transcript;

        }

        const input =
            document.getElementById("message");

        if (input) {

            input.value = transcript;

        }

    };

    // ==========================
    // Recognition Error
    // ==========================

    recognition.onerror = (event) => {

        console.error(
            "Speech Recognition Error:",
            event.error
        );

        isListening = false;

        if (window.setVoiceState && window.VoiceState) {

            setVoiceState(VoiceState.READY);

        }

        document.dispatchEvent(
            new CustomEvent("speech-recognition-error")
        );

        const mic =
            document.getElementById("micButton");

        if (mic) {

            mic.classList.remove("listening");

            mic.innerHTML = "🎤";

        }

    };

    // ==========================
    // Recognition Finished
    // ==========================

    recognition.onend = () => {

        isListening = false;

        if (window.setVoiceState && window.VoiceState) {

            setVoiceState(VoiceState.THINKING);

        }

        document.dispatchEvent(
            new CustomEvent("speech-recognition-end")
        );

        const mic =
            document.getElementById("micButton");

        if (mic) {

            mic.classList.remove("listening");

            mic.innerHTML = "🎤";

        }

    };

}

// ==========================================
// Start Listening
// ==========================================

function startListening() {

    if (!recognition) {

        initializeSpeechRecognition();

    }

    if (!recognition) return;

    if (isListening) return;

    recognition.lang = recognitionLanguage;

    recognition.start();

}

// ==========================================
// Stop Listening
// ==========================================

function stopListening() {

    if (!recognition) return;

    recognition.stop();

    isListening = false;

}

// ==========================================
// Language
// ==========================================

function setRecognitionLanguage(language) {

    recognitionLanguage = language;

    localStorage.setItem(
        "speechLanguage",
        language
    );

    if (recognition) {

        recognition.lang = language;

    }

}

function getRecognitionLanguage() {

    return recognitionLanguage;

}

// ==========================================
// Support
// ==========================================

function isSpeechRecognitionSupported() {

    return !!(
        window.SpeechRecognition ||
        window.webkitSpeechRecognition
    );

}

// ==========================================
// Expose
// ==========================================

window.initializeSpeechRecognition =
    initializeSpeechRecognition;

window.startListening =
    startListening;

window.stopListening =
    stopListening;

window.isSpeechRecognitionSupported =
    isSpeechRecognitionSupported;

window.setRecognitionLanguage =
    setRecognitionLanguage;

window.getRecognitionLanguage =
    getRecognitionLanguage;