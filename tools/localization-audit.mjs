import {readFile} from 'node:fs/promises';
const inventory=await readFile(process.argv[2],'utf8');
const files=[...new Set([...inventory.split(/\r?\n/).map(x=>x.match(/^(.+\.kt) \(/)?.[1]).filter(Boolean),...process.argv.slice(3)])];
let issues=0;
for(const file of files) {
 const source=await readFile(file,'utf8');
 const literals=[];
 const mask=source.replace(/\/\/[^\n]*|\/\*[\s\S]*?\*\/|"""[\s\S]*?"""|"(?:\\.|[^"\\])*"/g,(value,offset)=>{
  if(value.startsWith('"'))literals.push({value,offset});
  return value.replace(/[^\n]/g,' ');
 });
 const spans=[];
 for(const match of mask.matchAll(/\b(?:tr|word|CardDesign)\s*\(/g)) {
  const start=match.index;let depth=1,end=mask.indexOf('(',start)+1;
  while(end<mask.length && depth) {if(mask[end]=='(')depth++;if(mask[end]==')')depth--;end++;}
  spans.push([start,end]);
 }
 for(const literal of literals) {
  if(/[\u4e00-\u9fff]/.test(literal.value) && !spans.some(([a,b])=>literal.offset>a && literal.offset<b)) {
   // Reviewed input parsers/catalogs are intentionally bilingual; these are not visible UI literals.
   if(/(?:entity\/(?:Receipt|DisplayNames|SystemMessages)\.kt|screens\/ReceiptColumnRecognition\.kt)$/.test(file))continue;
   if(file.endsWith('/TransactionDateHeader.kt') && literal.value.includes('yyyy年M月d日'))continue;
   if(file.endsWith('/NotificationCopy.kt') && literal.value==='"每日"')continue;
   const line=source.slice(0,literal.offset).split('\n').length;
   console.log(file.split('/').slice(-2).join('/')+':'+line+' '+literal.value.slice(0,150));issues++;
  }
 }
}
console.log('AUDIT '+files.length+' Kotlin files; '+issues+' Chinese literals outside language-selection helpers.');
