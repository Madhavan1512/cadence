/**
 * Local-only text generation through Transformers.js. The model weights are fetched
 * from Hugging Face and cached by the browser's Cache API; inference itself runs on
 * the device (WebGPU when available, WASM otherwise). No inference API/token billing.
 * The user must explicitly choose to download a model. Model size and performance vary.
 */
const MODEL_TIERS = {
  LITE: { id:'onnx-community/Qwen2.5-0.5B-Instruct', webgpuDtype:'q4', wasmDtype:'q4', label:'Quick', description:'Smallest local model for faster everyday assistance.', approximateBytes:786_000_000, recommendedMemoryGb:4 },
  ADVANCED: { id:'onnx-community/Qwen2.5-1.5B-Instruct', webgpuDtype:'q4f16', wasmDtype:'q4', label:'Focus', description:'Larger local model for more involved reasoning; uses more memory and storage.', approximateWebGpuBytes:1_220_000_000, approximateWasmBytes:1_790_000_000, recommendedMemoryGb:8 }
};
let pipelinePromise=null, activeModel=null, activeDevice=null;
export async function inspectLocalAI(){
 const memory=Number(navigator.deviceMemory)||0;const gpu=Boolean(navigator.gpu);const wasm=typeof WebAssembly!=='undefined';
 let storageAvailableMb=null;
 if(navigator.storage?.estimate){
  try{const est=await navigator.storage.estimate();if(Number.isFinite(est?.quota)&&Number.isFinite(est?.usage))storageAvailableMb=Math.max(0,Math.round((est.quota-est.usage)/1_000_000));}catch{}
 }
 const recommendedTier=(memory>=8&&gpu&&(storageAvailableMb===null||storageAvailableMb>=1500))?'ADVANCED':'LITE';
 let recommendationReason;
 if(!wasm) recommendationReason='This browser does not expose WebAssembly, so the local model runtime is unavailable. Use the zero-download Instant Routine Coach and deterministic planner features.';
 else if(storageAvailableMb!==null&&storageAvailableMb<900) recommendationReason=`Browser storage currently reports only ~${storageAvailableMb} MB free, which may not hold a 786 MB+ model download. Use the 0 MB Instant Routine Coach or free up storage first.`;
 else if(memory>0&&memory<4) recommendationReason=`The browser reports only about ${memory} GB device memory. This is a coarse estimate, not free RAM. Local inference may fail or slow down other tabs; avoid the larger model and use Quick only as a cautious test.`;
 else if(memory>=8&&gpu) recommendationReason=`The browser reports about ${memory} GB device memory and WebGPU is available. Focus is the suggested first test, but actual free RAM, GPU memory, thermal limits and browser storage may still prevent it from running smoothly.`;
 else if(!gpu) recommendationReason=memory?`The browser reports about ${memory} GB device memory, but WebGPU is unavailable. Quick is the safer starting point because the larger model would use the slower WASM/CPU path.`:'No reliable memory estimate is available and WebGPU is unavailable. Start with Quick, or use the Instant Routine Coach if it is slow.';
 else recommendationReason=memory?`The browser reports about ${memory} GB device memory. This is only a coarse signal; start with Quick unless you have checked available memory and storage.`:'The browser does not expose a reliable memory estimate. Start with Quick and test before selecting the larger model.';
 return {webgpu:gpu,wasm,memoryGb:memory||null,storageAvailableMb,hardwareConcurrency:navigator.hardwareConcurrency||null,recommendedTier,browserInference:true,offlineCache:'Cache API (browser may evict storage)',cloudInference:false,modelSizes:{liteApproxMb:786,advancedWebGpuApproxMb:1220,advancedWasmApproxMb:1790},recommendationReason};
}
export async function loadLocalModel(tier='LITE',onProgress=()=>{},forceWasm=false){
 if(!MODEL_TIERS[tier])throw new Error('Unknown model tier.');
 if(pipelinePromise && activeModel===tier && (!forceWasm || activeDevice==='wasm'))return pipelinePromise;
 pipelinePromise=(async()=>{
   onProgress({status:'loading-library',message:'Loading the local inference engine…'});
   const {pipeline,env}=await import('https://cdn.jsdelivr.net/npm/@huggingface/transformers@4.3.2');
   env.allowRemoteModels=true;env.allowLocalModels=false;env.useBrowserCache=true;env.useWasmCache=true;
   const config=MODEL_TIERS[tier];
   const devices=!forceWasm&&navigator.gpu?['webgpu','wasm']:['wasm'];
   let lastError=null;
   for(const device of devices){
     const dtype=device==='webgpu'?config.webgpuDtype:config.wasmDtype;
     onProgress({status:'model-download',device,message:`Preparing ${config.label} on ${device.toUpperCase()}. Model files are large and additional runtime files may be needed.`});
     try{
       const generator=await pipeline('text-generation',config.id,{dtype,device,progress_callback:onProgress});
       activeModel=tier;activeDevice=device;return generator;
     }catch(error){
       lastError=error;
       if(device==='webgpu')onProgress({status:'fallback',message:'WebGPU could not initialise this model. Retrying locally with the WASM/CPU engine…'});
       else throw error;
     }
   }
   throw lastError||new Error('No supported local inference engine is available.');
 })().catch(err=>{pipelinePromise=null;activeModel=null;activeDevice=null;throw err;});
 return pipelinePromise;
}
export async function downloadLocalModel(tier='LITE',onProgress=()=>{}){
 const generator=await loadLocalModel(tier,onProgress);
 // A short warm-up completes loading and populates the browser cache without sending user data.
 try{await generator('You are a productivity planning assistant.',{max_new_tokens:1,do_sample:false});}
 catch(error){
   if(activeDevice!=='webgpu')throw error;
   pipelinePromise=null;activeModel=null;activeDevice=null;
   onProgress({status:'fallback',message:'The WebGPU model loaded but failed its local warm-up. Retrying with WASM/CPU…'});
   const fallback=await loadLocalModel(tier,onProgress,true);
   await fallback('You are a productivity planning assistant.',{max_new_tokens:1,do_sample:false});
 }
 const config=MODEL_TIERS[tier],bytes=activeDevice==='webgpu'?(config.approximateWebGpuBytes||config.approximateBytes):(config.approximateWasmBytes||config.approximateBytes);
 return {ready:true,tier,label:config.label,modelId:config.id,device:activeDevice,storage:'Browser-managed model cache',approximateModelMb:Math.round(bytes/1_000_000)};
}
export async function runLocalAI(prompt,{tier='LITE',onProgress=()=>{},maxNewTokens=180}={}){
 if(typeof prompt!=='string'||!prompt.trim())throw new Error('Enter a prompt first.');
 let generator=await loadLocalModel(tier,onProgress);
 try{
   const output=await generator(prompt,{max_new_tokens:maxNewTokens,do_sample:true,temperature:0.4,return_full_text:false});
   const text=output?.[0]?.generated_text;
   if(!text)throw new Error('The local model did not return text.');
   return typeof text==='string'?text:JSON.stringify(text);
 }catch(error){
   if(activeDevice!=='webgpu')throw error;
   pipelinePromise=null;activeModel=null;activeDevice=null;
   onProgress({status:'fallback',message:'WebGPU inference failed. Retrying on this device with WASM/CPU…'});
   generator=await loadLocalModel(tier,onProgress,true);
   const output=await generator(prompt,{max_new_tokens:maxNewTokens,do_sample:true,temperature:0.4,return_full_text:false});
   const text=output?.[0]?.generated_text;
   if(!text)throw new Error('The local model did not return text.');
   return typeof text==='string'?text:JSON.stringify(text);
 }
}
export function getLocalModelTiers(){return MODEL_TIERS;}
export function getRecommendedLocalTier(info){return info?.recommendedTier==='ADVANCED'?'ADVANCED':'LITE';}
