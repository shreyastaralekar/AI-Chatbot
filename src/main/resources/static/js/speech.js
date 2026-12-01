// speech.js

let speechEnabled = true;
let autoSpeakEnabled = false;

let currentVoice = null;
let availableVoices = [];
let currentUtterance = null;
let selectedLanguage = "en-US";
let speechRate = 1;

let speechPitch = 1;

let speechVolume = 1;
function setSpeechLanguage(language){

    selectedLanguage = language;

    loadVoices();

}
function isSpeechSupported() {
    return "speechSynthesis" in window;
}

function loadSpeechSettings() {
    autoSpeakEnabled =
        localStorage.getItem("autoSpeakEnabled") === "true";
    speechRate =
        Number(localStorage.getItem("speechRate") ?? 1);

    speechPitch =
        Number(localStorage.getItem("speechPitch") ?? 1);

    speechVolume =
        Number(localStorage.getItem("speechVolume") ?? 1);
}

function setAutoSpeak(enabled) {
    autoSpeakEnabled = enabled;
    localStorage.setItem("autoSpeakEnabled", enabled);
}

function isAutoSpeakEnabled() {
    return autoSpeakEnabled;
}

function loadVoices() {

    if (!isSpeechSupported()) return;

    availableVoices = speechSynthesis.getVoices();

    if (availableVoices.length === 0) return;
    currentVoice =
        availableVoices.find(
            voice => voice.lang === selectedLanguage
        ) ||

        availableVoices.find(
            voice => voice.lang.startsWith(
                selectedLanguage.split("-")[0]
            )
        ) ||

        availableVoices[0];
    const voiceSelect =
        document.getElementById("voiceSelect");

    if(voiceSelect){

        voiceSelect.innerHTML="";

        availableVoices.forEach(voice=>{

            const option =
                document.createElement("option");

            option.value = voice.name;

            option.textContent =
                `${voice.name} (${voice.lang})`;

            voiceSelect.appendChild(option);

        });

        const savedVoice =
            localStorage.getItem("voiceName");

        if(savedVoice){

            voiceSelect.value = savedVoice;

            currentVoice =
                availableVoices.find(
                    v=>v.name===savedVoice
                );

        }

    }
}
function setVoice(name){

    currentVoice =
        availableVoices.find(
            voice=>voice.name===name
        );

    localStorage.setItem(
        "voiceName",
        name
    );

}
function speak(text) {

    if (!speechEnabled) return;

    if (!isSpeechSupported()) return;

    if (!text || !text.trim()) return;

    stopSpeaking();

    currentUtterance = new SpeechSynthesisUtterance(
        text.replace(/\s+/g, " ").trim()
    );

    if (currentVoice) {

        currentUtterance.voice = currentVoice;

    }

    currentUtterance.rate = speechRate;

    currentUtterance.pitch = speechPitch;

    currentUtterance.volume = speechVolume;

    // ==========================
    // Speech Started
    // ==========================

    currentUtterance.onstart = () => {

        isSpeaking = true;

        isPaused = false;

        setVoiceState(VoiceState.SPEAKING);

        document.dispatchEvent(
            new CustomEvent("speech-start")
        );

    };

    // ==========================
    // Speech Paused
    // ==========================

    currentUtterance.onpause = () => {

        isPaused = true;

        document.dispatchEvent(
            new CustomEvent("speech-pause")
        );

    };

    // ==========================
    // Speech Resumed
    // ==========================

    currentUtterance.onresume = () => {

        isPaused = false;

        document.dispatchEvent(
            new CustomEvent("speech-resume")
        );

    };

    // ==========================
    // Speech Finished
    // ==========================

    currentUtterance.onend = () => {

        isSpeaking = false;

        isPaused = false;

        currentUtterance = null;

        setVoiceState(VoiceState.READY);

        document.dispatchEvent(
            new CustomEvent("speech-end")
        );

    };

    // ==========================
    // Speech Error
    // ==========================

    currentUtterance.onerror = () => {

        isSpeaking = false;

        isPaused = false;

        currentUtterance = null;

        setVoiceState(VoiceState.READY);

        document.dispatchEvent(
            new CustomEvent("speech-end")
        );

    };

    speechSynthesis.speak(currentUtterance);

}
function setSpeechRate(rate){

    speechRate = Number(rate);

    localStorage.setItem("speechRate", speechRate);

}

function setSpeechPitch(pitch){

    speechPitch = Number(pitch);

    localStorage.setItem("speechPitch", speechPitch);

}

function setSpeechVolume(volume){

    speechVolume = Number(volume);

    localStorage.setItem("speechVolume", speechVolume);

}

function getSpeechRate(){

    return speechRate;

}

function getSpeechPitch(){

    return speechPitch;

}

function getSpeechVolume(){

    return speechVolume;

}
function pauseSpeaking() {

    if (
        speechSynthesis.speaking &&
        !speechSynthesis.paused
    ) {
        speechSynthesis.pause();
    }

}

function resumeSpeaking() {

    if (speechSynthesis.paused) {
        speechSynthesis.resume();
    }

}

function stopSpeaking() {

    if (!isSpeechSupported()) return;

    speechSynthesis.cancel();

    currentUtterance = null;

    isSpeaking = false;

    isPaused = false;

    setVoiceState(VoiceState.READY);

    document.dispatchEvent(
        new CustomEvent("speech-end")
    );

}
// ==========================================
// Update Voice UI
// ==========================================
// ==========================================
// Update Voice UI
// ==========================================

function updateVoiceUI(state) {

    const status =
        document.getElementById("voiceStatus");

    const mic =
        document.getElementById("micButton");

    if (!status || !mic) {

        return;

    }

    // Reset classes
    mic.classList.remove(
        "listening",
        "thinking",
        "speaking"
    );

    switch (state) {

        case VoiceState.READY:

            status.innerHTML =
                '<span class="voice-dot green"></span>Ready';

            mic.innerHTML = "🎤";

            mic.title = "Start Voice Input";

            break;

        case VoiceState.LISTENING:

            status.innerHTML =
                '<span class="voice-dot red"></span>Listening...';

            mic.innerHTML = "🔴";

            mic.title = "Listening...";

            mic.classList.add("listening");

            break;

        case VoiceState.THINKING:

            status.innerHTML =
                '<span class="voice-dot orange"></span>Thinking...';

            mic.innerHTML = "🤖";

            mic.title = "AI is thinking...";

            mic.classList.add("thinking");

            break;

        case VoiceState.SPEAKING:

            status.innerHTML =
                '<span class="voice-dot blue"></span>Speaking...';

            mic.innerHTML = "🔊";

            mic.title = "AI is speaking";

            mic.classList.add("speaking");

            break;

        default:

            status.innerHTML =
                '<span class="voice-dot green"></span>Ready';

            mic.innerHTML = "🎤";

            mic.title = "Start Voice Input";

    }

}
function isSpeakingNow() {
    return speechSynthesis.speaking;
}

function isPausedNow() {
    return speechSynthesis.paused;
}

speechSynthesis.onvoiceschanged = loadVoices;

window.isSpeechSupported = isSpeechSupported;
window.loadVoices = loadVoices;

window.speak = speak;
window.pauseSpeaking = pauseSpeaking;
window.resumeSpeaking = resumeSpeaking;
window.stopSpeaking = stopSpeaking;
window.setSpeechLanguage = setSpeechLanguage;
window.isSpeakingNow = isSpeakingNow;
window.isPausedNow = isPausedNow;

window.setAutoSpeak = setAutoSpeak;
window.isAutoSpeakEnabled = isAutoSpeakEnabled;
window.loadSpeechSettings = loadSpeechSettings;
window.setSpeechRate = setSpeechRate;

window.setSpeechPitch = setSpeechPitch;

window.setSpeechVolume = setSpeechVolume;

window.getSpeechRate = getSpeechRate;

window.getSpeechPitch = getSpeechPitch;

window.getSpeechVolume = getSpeechVolume;
window.setVoice = setVoice;
// ==========================================
// Voice States
// ==========================================

const VoiceState = {

    READY: "ready",

    LISTENING: "listening",

    THINKING: "thinking",

    SPEAKING: "speaking"

};

let currentVoiceState = VoiceState.READY;
function setVoiceState(state) {

    currentVoiceState = state;

    updateVoiceUI(state);

}

function getVoiceState() {

    return currentVoiceState;

}window.setVoiceState = setVoiceState;
window.getVoiceState = getVoiceState;
window.VoiceState = VoiceState;