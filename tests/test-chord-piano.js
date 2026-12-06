"use strict";
const assert = require("node:assert/strict");
const fs = require("node:fs");
const vm = require("node:vm");
const source = fs.readFileSync(process.argv[2] || __dirname + "/chord-piano.html", "utf8").match(/<script>\s*([\s\S]*?)<\/script>/)[1];

function harness({ online = true, missing = false, slow = false, timeout = false } = {}) {
    const names = ["C","Db","D","Eb","E","F","Gb","G","Ab","A","Bb","B"];
    const bank = {}, voices = [], synths = [], starts = [], events = {}, pending = [];
    for (let midi=36; midi<=95; midi++) {
        bank[names[midi%12]+(Math.floor(midi/12)-1)]="data:audio/mp3;base64,"+Buffer.from([midi]).toString("base64");
    }
    class AudioContext {
        constructor(){ this.state="running"; this.currentTime=1; this.destination={}; }
        decodeAudioData(bytes, resolve) { const sample={midi:new Uint8Array(bytes)[0]}; resolve(sample);return Promise.resolve(sample); }
        createBufferSource(){
            const voice={playbackRate:{value:1},connect(){},disconnect(){},start(t){this.startTime=t;},stop(t){this.stopTime=t;}};
            voices.push(voice); return voice;
        }
        createGain(){return {gain:{setValueAtTime(){},linearRampToValueAtTime(){}},connect(){},disconnect(){}};}
        close(){this.state="closed";}
    }
    class SynthSequence {
        constructor(){this.tracks=[];}
        addTrack(){return this.tracks.push({})-1;}
        setInstrument(index,program){this.tracks[index].program=program;}
        appendNote(index,pitch,duration,volume){Object.assign(this.tracks[index],{pitch,duration,volume});}
    }
    class CreateSynth {
        constructor(){synths.push(this);this.stopped=0;}
        init(params){
            this.params=params;
            const notes=params.sequence.tracks.map(t=>"acoustic_grand_piano:"+names[t.pitch%12]+(Math.floor(t.pitch/12)-1));
            const result={loaded: missing?notes.slice(1):notes,cached:[],error:[]};
            if(timeout) return new Promise(()=>{});
            if(slow) return new Promise(resolve=>pending.push(()=>resolve(result)));
            return Promise.resolve(result);
        }
        prime(){this.buffer={};return Promise.resolve({status:"running"});}
        getAudioBuffer(){return this.buffer;}
        start(){starts.push(this);}
        stop(){this.stopped++;}
    }
    const fake={AudioContext,ABCJS:{synth:{CreateSynth,SynthSequence}},MIDI:{Soundfont:{acoustic_grand_piano:bank}},
        navigator:{onLine:online}, console:{warn(){}},
        atob: v=>Buffer.from(v,"base64").toString("binary"),
        setTimeout: (fn,ms)=>setTimeout(fn,timeout?Math.min(ms,10):ms),clearTimeout,
        addEventListener:(name,fn)=>events[name]=fn};
    fake.window=fake;
    vm.createContext(fake); vm.runInContext(source,fake);
    return {fake,voices,synths,starts,pending,events};
}

(async()=>{
    let h=harness();
    assert.equal(await h.fake.playChord([60,64,67]),true);
    assert.equal(h.starts.length,1);
    assert.deepEqual(JSON.parse(JSON.stringify(h.synths[0].params.sequence.tracks)),[
        {program:0,pitch:60,duration:1,volume:105},{program:0,pitch:64,duration:1,volume:105},{program:0,pitch:67,duration:1,volume:105}]);
    assert.equal(h.synths[0].params.options.soundFontUrl,"https://paulrosen.github.io/midi-js-soundfonts/FluidR3_GM/");
    assert.equal(h.synths[0].params.options.soundFontVolumeMultiplier,3);
    assert.equal(h.synths[0].params.millisecondsPerMeasure,1200);
    h.fake.stopChord(); assert.equal(h.starts[0].stopped,1);
    h=harness({online:false});
    assert.equal(await h.fake.playChord([24,60,108]),true);
    assert.equal(h.synths.length,0);
    assert.deepEqual(h.voices.map(v=>v.buffer.midi),[36,60,84]);
    assert.deepEqual(h.voices.map(v=>v.playbackRate.value),[.5,1,4]);
    assert.ok(h.voices.every(v=>v.startTime===h.voices[0].startTime));
    h.fake.stopChord(); assert.ok(h.voices.every(v=>v.stopTime===undefined));
    h=harness({missing:true});
    assert.equal(await h.fake.playChord([60,64,67]),true);
    assert.equal(h.starts.length,0); assert.equal(h.voices.length,3);
    h=harness({slow:true});
    const old=h.fake.playChord([60,64,67]), latest=h.fake.playChord([57,60,64]);
    h.pending[0](); h.pending[1]();
    assert.equal(await old,false);assert.equal(await latest,true);assert.equal(h.starts.length,1);assert.equal(h.starts[0],h.synths[1]);
    h=harness({slow:true});
    const cancelled=h.fake.playChord([60,64,67]);
    h.fake.stopChord();h.pending[0]();assert.equal(await cancelled,false);assert.equal(h.starts.length,0);assert.equal(h.voices.length,0);
    h=harness({timeout:true});
    assert.equal(await h.fake.playChord([60,64,67]),true);
    assert.equal(h.starts.length,0);assert.equal(h.voices.length,3);
    assert.equal(await h.fake.playChord([NaN,"C4",128]),false);
    h.events.pagehide();
    console.log("Piano audio routing: online exact source, offline pitch correction, simultaneous playback, fallback, stale-click cancellation, timeout, invalid input; 7 cases passed.");
})().catch(e=>{console.error(e);process.exit(1);});
