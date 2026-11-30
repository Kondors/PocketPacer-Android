// Regenerate synthetic parity fixtures from a pinned web checkout. Requires Node 26+.
const fs=require('node:fs'),path=require('node:path'),cp=require('node:child_process');
const root=path.resolve('artifacts/web-parity-reference');
const web=process.argv[2] || '../Firebase hackathon/PocketPacer';
const ref=process.argv[3] || 'd89560f';
for(const name of ['weekly','safety','signals','options','basePlan','timing']){
 const file=path.join(root,'src/plan',name+'.ts');fs.mkdirSync(path.dirname(file),{recursive:true});
 fs.writeFileSync(file,cp.execFileSync('git',['-C',web,'show',ref+':src/plan/'+name+'.ts']).toString().replace(/from '(\.\.?\/[^']+)'/g, (m,p)=>"from '"+p+".ts'"));
}
fs.mkdirSync(path.join(root,'src/data'),{recursive:true});
fs.writeFileSync(path.join(root,'src/data/demo.ts'),"export function dayToDate(day: number): Date { return new Date(Date.UTC(2026,10,29 + day,12)); }\n");
const {planToday}=require(path.join(root,'src/plan/basePlan.ts'));
const {planForSlot}=require(path.join(root,'src/plan/timing.ts'));
const {weeklyVolume}=require(path.join(root,'src/plan/weekly.ts'));
const {boundsFor}=require(path.join(root,'src/plan/options.ts'));
const weekly=[[],[0,0,0,0],[10,40,40,40],[27,40,40,40],[28,40,40,40],[50,40,40,40],[40],[10,20]].map(weeks=>({weeks,expected:weeklyVolume(weeks)}));
const specs=[
 {name:'good',checkIn:'great'},{name:'good-note',checkIn:'ok',hasNote:true},{name:'weather-flexible',checkIn:'ok',warning:true},
 {name:'tired',checkIn:'tired'},{name:'one-concern',checkIn:'great',concerns:1},{name:'sore',checkIn:'sore'},{name:'two-concerns',checkIn:'ok',concerns:2},
 {name:'tired-near-weekly-cap',checkIn:'tired',weekKm:55},{name:'one-concern-near-cap',checkIn:'great',concerns:1,weekKm:57.5},
 {name:'rest-no-note',type:'rest',checkIn:'great'},{name:'rest-request',type:'rest',checkIn:'great',hasNote:true},
 {name:'rest-consecutive',type:'rest',checkIn:'great',hasNote:true,consecutive:3},
 {name:'rest-tired',type:'rest',checkIn:'tired',hasNote:true},{name:'rest-concern',type:'rest',checkIn:'great',hasNote:true,concerns:1},
 {name:'rest-completed',type:'rest',checkIn:'great',hasNote:true,completed:true},
 {name:'rest-cap',type:'rest',checkIn:'great',hasNote:true,weekKm:59},
 {name:'rest-two-km-left',type:'rest',checkIn:'great',hasNote:true,weekKm:58},
];
const bounds=specs.map(spec=>{
 const type=spec.type||'tempo';const stats={weeklyCapKm:60,weekToDateKm:spec.weekKm??20,typicalEasyKm:8,consecutiveRunDays:spec.consecutive||0,completedToday:spec.completed?[{type:'running',distanceKm:5}]:[],hrvLastNight:spec.concerns?30:null,hrvBaseline:spec.concerns?{low:55,high:75}:null,hrvBelowBaselineNights:1,sleepLastNightMin:spec.concerns===2?300:null,sleepNeedMin:spec.concerns===2?480:null,restingHr:null,restingHrAvg28d:null,bodyBatteryMax:null};
 const result=boundsFor({sessionType:type,distanceKm:type==='rest'?0:8,stats},spec.checkIn,!!spec.hasNote||!!spec.warning,!!spec.hasNote);
 return {...spec,type,expected:{types:result.allowedTypes,minKm:result.minKm,maxKm:result.maxKm,readiness:result.readiness}};
});
fs.mkdirSync('app/src/test/resources/parity',{recursive:true});
fs.writeFileSync('app/src/test/resources/parity/web-policy.json',JSON.stringify({source:'daaaaaavis/PocketPacer@'+ref,weekly,bounds,demoPlans:['morning','midday','evening'].map(slot=>{const p=planForSlot(planToday(JSON.parse(fs.readFileSync('app/src/main/assets/demo.json'))),slot);return {date:'2026-11-29',slot,type:p.sessionType,km:p.distanceKm,target:p.stats.weeklyTargetKm,cap:p.stats.weeklyCapKm,week:p.stats.weekToDateKm};})},null,2)+'\n');
console.log('Generated '+weekly.length+' weekly and '+bounds.length+' bounds cases from web source.');
