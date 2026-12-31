import {evaluateRegex} from './regex-engine.mjs';
self.onmessage=e=>{try{self.postMessage({ok:true,...evaluateRegex(e.data.pattern,e.data.flags,e.data.text)})}catch(err){self.postMessage({ok:false,error:err.message||'Invalid pattern.'})}};
