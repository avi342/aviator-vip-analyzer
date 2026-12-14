'use strict';
const fs=require('fs'),vm=require('vm'),assert=require('assert');
const sandbox={window:{},Date,Math,Number};
vm.runInNewContext(fs.readFileSync('web-platform/robo1-engine.js','utf8'),sandbox);
const engine=sandbox.window.Robo1Engine;
assert(engine && typeof engine.analyze==='function','engine export missing');
const empty=engine.analyze([]);
assert.strictEqual(empty.status,'AGUARDANDO HISTÓRICO');
assert.strictEqual(empty.total,4);
const sample=Array.from({length:80},(_,i)=>({v:[1.25,2.4,3.1,1.6,4.2,1.3,12.5,2.2,1.4,3.4][i%10],t:1700000000000+i*45000}));
const out=engine.analyze(sample,1700000000000+80*45000);
assert.strictEqual(out.total,4);
assert.strictEqual(out.rounds,80);
assert.strictEqual(out.signals.length,4);
for(const s of out.signals){
 assert(Number.isInteger(s.cases)&&s.cases>=0,'invalid cases');
 assert(Number.isInteger(s.hits)&&s.hits>=0&&s.hits<=s.cases,'invalid hits');
 assert(Number.isInteger(s.rate)&&s.rate>=0&&s.rate<=100,'invalid rate');
 assert.strictEqual(s.active,s.cases>=2&&s.rate>=30,'activation threshold mismatch');
}
const isolated=engine.analyze(sample.slice(0,11));
assert.strictEqual(isolated.status,'AGUARDANDO HISTÓRICO');
console.log('OK: engine loads; empty/short histories wait; four analyses return bounded, consistent statistics.');
