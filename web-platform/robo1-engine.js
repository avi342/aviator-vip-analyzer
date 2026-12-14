/* Motor Robô 1 Windows/Web — quatro análises independentes.
   Entrada cronológica: [{v:number,t:number}]. Sem previsão garantida. */
(function(g){
'use strict';
const cat=v=>v<2?0:v<10?1:2;
const signature=a=>[a.filter(v=>v<2).length,a.filter(v=>v>=2&&v<3).length,a.filter(v=>v>=3).length];
function analyze(input, now=Date.now()){
 const rows=(input||[]).filter(x=>x&&Number.isFinite(x.v)&&x.v>=1&&x.v<50000).slice(-2000);
 const s=rows.map(x=>x.v), ts=rows.map(x=>Number(x.t)||0);
 const result=[];
 function add(name,cases,hits){const rate=cases?Math.floor(hits*100/cases):0;result.push({name,cases,hits,rate,active:cases>=2&&rate>=30});}
 if(s.length<12)return {status:'AGUARDANDO HISTÓRICO',active:0,total:4,signals:result,opportunity:false,rounds:s.length};
 // 1. Reações semelhantes: assinatura de faixas nas últimas cinco casas.
 const cur=signature(s.slice(-5));let cases=0,hits=0;
 for(let i=0;i+5<s.length-0;i++){if(i+5>=s.length)break;const old=signature(s.slice(i,i+5));const d=cur.reduce((n,v,k)=>n+Math.abs(v-old[k]),0);if(d<=2){cases++;if(s[i+5]>=3)hits++;}}
 add('Reações semelhantes',cases,hits);
 // 2. Padrão de cores desde o último 10x.
 const lastPink=s.map((v,i)=>v>=10?i:-1).reduce((a,b)=>Math.max(a,b),-1);
 const colors=s.slice(lastPink+1).map(cat).slice(-5);cases=0;hits=0;
 if(colors.length>=2)for(let i=0;i+colors.length<s.length;i++){const w=s.slice(i,i+colors.length);if(!w.some(v=>v>=10)&&w.map(cat).every((v,k)=>v===colors[k])){cases++;if(s[i+colors.length]>=3)hits++;}}
 add('Padrão de cores',cases,hits);
 // 3. Casa atual após 10x+ comparada a ciclos históricos.
 const house=lastPink>=0?s.length-1-lastPink:-1;cases=0;hits=0;
 if(house>=1&&house<=20)for(let i=0;i<s.length-house;i++){if(s[i]>=10){const another=s.slice(i+1,i+house).some(v=>v>=10);if(!another){cases++;if(s[i+house]>=3)hits++;}}}
 add('Casas após 10x+',cases,hits);
 // 4. Minutos desde o último 10x+ comparados aos intervalos históricos.
 const lastTime=lastPink>=0?ts[lastPink]:0;const minute=lastTime>0?Math.floor((now-lastTime)/60000):-1;cases=0;hits=0;
 if(minute>=1&&minute<=60){const pinks=s.map((v,i)=>v>=10?i:-1).filter(i=>i>=0);for(let j=1;j<pinks.length;j++){const a=pinks[j-1],b=pinks[j],t0=ts[a],t1=ts[b];if(t0>0&&t1>t0&&Math.floor((t1-t0)/60000)===minute&&b+1<s.length){cases++;if(s[b+1]>=3)hits++;}}}
 add('Intervalo entre 10x+',cases,hits);
 const active=result.filter(x=>x.active).length;
 return {status:active>=3?'POSSÍVEL OPORTUNIDADE':'AGUARDANDO CONVERGÊNCIA',active,total:4,signals:result,opportunity:active>=3,rounds:s.length,house,minute};
}
g.Robo1Engine={analyze};
})(window);
