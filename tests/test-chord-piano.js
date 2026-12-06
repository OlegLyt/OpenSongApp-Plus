"use strict";
const assert = require("node:assert/strict");
const fs = require("node:fs");
const vm = require("node:vm");
const source = fs.readFileSync(process.argv[2] || __dirname + "/chord-piano.html", "utf8").match(/<script>\s*([\s\S]*?)<\/script>/)[1];

function harness({ online = true, missing = false, slow = false, timeout = false, fetchFail = false, fetchSlow = false, fetchTimeout = false } = {}) {
    const names = ["C","Db","D","Eb","E","F","Gb","G","Ab","A","Bb","B"];
    const bank = {}, voices = [], synths = [], starts = [], events = {}, pending = [], fetched = [], fetchPending = [];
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
        constructor(){this.tracks=[];this.starts=[];this.totalDuration=0;}
        addTrack(){this.starts.push(0);return this.tracks.push({})-1;}
        setInstrument(index,program){this.tracks[index].program=program;}
        appendNote(index,pitch,duration,volume){Object.assign(this.tracks[index],{pitch,duration,volume,start:this.starts[index]}); this.starts[index]+=duration;this.totalDuration=Math.max(this.totalDuration,this.starts[index]);}
    }
    class CreateSynth {
        constructor(){synths.push(this);this.stopped=0;}
        init(params){
            this.params=params;
            const programs={0:"acoustic_grand_piano",25:"acoustic_guitar_steel",105:"banjo"};
            const notes=params.sequence.tracks.map(t=>programs[t.program]+":"+names[t.pitch%12]+(Math.floor(t.pitch/12)-1));
            const result={loaded: missing?notes.filter(note=>note!==notes[0]):notes,cached:[],error:[]};
            if(timeout) return new Promise(()=>{});
            if(slow) return new Promise(resolve=>pending.push(()=>resolve(result)));
            return Promise.resolve(result);
        }
        prime(){this.buffer={};return Promise.resolve({status:"running"});}
        getAudioBuffer(){return this.buffer;}
        start(){starts.push(this);}
        stop(){this.stopped++;}
    }
    const ukuleleRoots={C4:60,D4:62,E4:64,"F#4":66,G4:67,A4:69,B4:71,"C#5":73,"D#5":75,F5:77,G5:79,A5:81,C6:84};
    function fetch(url,options) {
        fetched.push({url,options});
        const name=decodeURIComponent(url.split("/").pop()).replace(/\.flac$/,"");
        const root=ukuleleRoots[name];
        assert.notEqual(root,undefined,"unexpected recording URL "+url);
        const response={ok:!fetchFail,headers:{get(){return "1";}},arrayBuffer(){return Promise.resolve(Uint8Array.of(root).buffer);}};
        if(fetchTimeout||fetchSlow) return new Promise((resolve,reject)=>{
            if(fetchSlow) fetchPending.push(()=>resolve(response));
            if(options.signal) options.signal.addEventListener("abort",()=>reject(new Error("cancelled")));
        });
        return Promise.resolve(response);
    }
    const fake={AudioContext,ABCJS:{synth:{CreateSynth,SynthSequence}},MIDI:{Soundfont:{acoustic_grand_piano:bank}},
        navigator:{onLine:online}, console:{warn(){}}, fetch, AbortController,
        atob: v=>Buffer.from(v,"base64").toString("binary"),
        setTimeout: (fn,ms)=>setTimeout(fn,(timeout||fetchTimeout)?Math.min(ms,10):ms),clearTimeout,
        addEventListener:(name,fn)=>events[name]=fn};
    fake.window=fake;
    vm.createContext(fake); vm.runInContext(source,fake);
    return {fake,voices,synths,starts,pending,events,fetched,fetchPending};
}

(async()=>{
    let h=harness();
    assert.equal(await h.fake.playChord([60,64,67]),true);
    assert.equal(h.starts.length,1);
    assert.deepEqual(JSON.parse(JSON.stringify(h.synths[0].params.sequence.tracks)),[
        {program:0,pitch:60,duration:1,volume:105,start:0},{program:0,pitch:64,duration:1,volume:105,start:0},{program:0,pitch:67,duration:1,volume:105,start:0}]);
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
    async function waitResult(h,id){
        for(let i=0;i<100;i++){
            const result=h.fake.previewResult(id);
            if(result!==-1) return result;
            await new Promise(r=>setTimeout(r,1));
        }
        throw Error("request did not settle");
    }
    function assertStrum(sequence, pitches, paired=false){
        const expected = [];
        pitches.forEach((pitch,index)=>{
            expected.push({pitch,start:index*20/1200});
            if(paired) expected.push({pitch,start:(index*20+8)/1200});
        });
        assert.deepEqual(JSON.parse(JSON.stringify(sequence.tracks.map(t=>t.pitch))), expected.map(t=>t.pitch));
        sequence.tracks.forEach((track,i)=>assert.ok(Math.abs(track.start-expected[i].start)<1e-12));
    }
    h=harness();
    assert.equal(h.fake.playChordRequest(1,"g",[40,45,52]),-1);
    assert.equal(h.fake.previewResult(1),-1);
    assert.equal(await waitResult(h,1),1);
    assert.equal(h.starts.length,1);
    assert.ok(h.synths[0].params.sequence.tracks.every(t=>t.program===25));
    assertStrum(h.synths[0].params.sequence,[40,45,52]);
    assert.equal(h.fake.playChordRequest(2,"b",[50,55,59,62]),-1);
    assert.equal(h.fake.previewResult(1),0);
    assert.equal(await waitResult(h,2),1);
    assert.ok(h.synths[1].params.sequence.tracks.every(t=>t.program===105));
    assertStrum(h.synths[1].params.sequence,[50,55,59,62]);
    assert.equal(h.fake.playChordRequest(3,"B",[67,50,55,59,62]),-1);
    assert.equal(await waitResult(h,3),1);
    assert.ok(h.synths[2].params.sequence.tracks.every(t=>t.program===105));
    assertStrum(h.synths[2].params.sequence,[67,50,55,59,62]);
    h.fake.stopChord();
    assert.equal(h.fake.previewResult(3),0);

    h=harness();
    h.fake.playChordRequest(13,"m",[55,62,69,76]);
    assert.equal(await waitResult(h,13),1);
    const mandolin=h.synths[0].params.sequence;
    assert.ok(mandolin.tracks.every(t=>t.program===25&&t.duration===0.75&&t.volume===55));
    assert.deepEqual(JSON.parse(JSON.stringify(mandolin.tracks.map(t=>t.pitch))),[55,55,62,62,69,69,76,76]);
    assertStrum(mandolin,[55,62,69,76],true);
    h.fake.playChordRequest(14,"c",[50,55,59,62]);
    assert.equal(await waitResult(h,14),1);
    const cavaquinho=h.synths[1].params.sequence;
    assert.ok(cavaquinho.tracks.every(t=>t.program===25&&t.duration===0.68&&t.volume===96));
    assertStrum(cavaquinho,[50,55,59,62]);
    h=harness({missing:true});
    h.fake.playChordRequest(15,"m",[55,62,69]);
    assert.equal(await waitResult(h,15),0);assert.equal(h.voices.length,0);
    h.fake.playChordRequest(16,"c",[50,55,59]);
    assert.equal(await waitResult(h,16),0);assert.equal(h.voices.length,0);
    h=harness({missing:true});
    h.fake.playChordRequest(4,"g",[40,45,52]);
    assert.equal(await waitResult(h,4),0);
    assert.equal(h.voices.length,0,"string lookup failure must not use piano");

    h=harness();
    h.fake.playChordRequest(5,"u",[61,66,73,74,84]);
    assert.equal(await waitResult(h,5),1);
    assert.equal(h.synths.length,0);
    assert.equal(h.fetched.length,4,"nearest root duplicates should share download");
    assert.ok(h.fetched.some(f=>f.url.endsWith("F%234.flac")));
    assert.ok(h.fetched.every(f=>f.url.startsWith("https://raw.githubusercontent.com/freepats/ukulele1/86d345f6f7b79a106ace98eca0da19b087786dba/samples/")));
    assert.deepEqual(h.voices.map(v=>v.buffer.midi),[60,66,73,73,84]);
    const expected=[Math.pow(2,1/12-5/1200),Math.pow(2,-11/1200),1,Math.pow(2,1/12),Math.pow(2,4/1200)];
    h.voices.forEach((v,i)=>{
        assert.ok(Math.abs(v.playbackRate.value-expected[i])<1e-12);
        assert.ok(Math.abs(v.startTime-h.voices[0].startTime-i*0.020)<1e-12);
    });
    h.fake.navigator.onLine=false;
    h.fake.playChordRequest(6,"u",[61,66,73]);
    assert.equal(await waitResult(h,6),1,"cached recordings should work in disconnected page");
    assert.equal(h.fetched.length,4);
    h.fake.playChordRequest(7,"u",[69]); // uncached root
    assert.equal(await waitResult(h,7),0);
    assert.equal(h.fetched.length,4);
    
    h=harness();
    // High-G ukulele preserves the descending physical string sweep rather than pitch order.
    h.fake.playChordRequest(17,"u",[67,60,64,69]);
    assert.equal(await waitResult(h,17),1);
    assert.deepEqual(h.voices.map(v=>v.buffer.midi),[67,60,64,69]);
    h.voices.forEach((v,i)=>assert.ok(Math.abs(v.startTime-h.voices[0].startTime-i*0.020)<1e-12));

    h=harness({fetchFail:true});
    h.fake.playChordRequest(8,"u",[60,64]);
    assert.equal(await waitResult(h,8),0);assert.equal(h.voices.length,0);
    h=harness({fetchTimeout:true});
    h.fake.playChordRequest(9,"u",[60,64]);assert.equal(await waitResult(h,9),0);
    assert.ok(h.fetched.every(f=>f.options.signal.aborted));
    
    h=harness({fetchSlow:true});
    h.fake.playChordRequest(10,"u",[60,64]);
    assert.equal(h.fake.previewResult(10),-1);
    h.fake.playChordRequest(11,"u",[67,69]);
    assert.equal(h.fake.previewResult(10),0);
    assert.ok(h.fetched.slice(0,2).every(f=>f.options.signal.aborted));
    h.fetchPending[0]();h.fetchPending[1](); // stale resolutions cannot play
    h.fetchPending[2]();h.fetchPending[3]();
    assert.equal(await waitResult(h,11),1);
    assert.deepEqual(h.voices.map(v=>v.buffer.midi),[67,69]);
    h.fake.playChordRequest(12,"x",[60]);
    assert.equal(await waitResult(h,12),0);
    console.log("Instrument chord routing: piano compatibility, GM guitar and both banjos, recorded ukulele, steel-guitar approximations for mandolin and cavaquinho, downstroke timing and physical string order, tuning, cache/offline, sample failure/timeout, status and cancellation passed.");
})().catch(e=>{console.error(e);process.exit(1);});
