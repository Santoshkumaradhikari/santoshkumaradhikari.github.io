use nepal_adblock::Shield;
fn main() {
 let mut args=std::env::args().skip(1);
 let d=std::path::PathBuf::from(args.next().expect("list directory"));
 let manifest:serde_json::Value=serde_json::from_str(&std::fs::read_to_string(args.next().expect("manifest")).unwrap()).unwrap();
 let mut checked=0;
 for r in manifest.as_array().unwrap(){
  if r["status"]!="candidate_pass" || r["format"]!="abp" {continue}
  let id=r["id"].as_str().unwrap();
  let text=std::fs::read_to_string(d.join(format!("{id}.txt"))).unwrap();
  let sh=Shield::build(&[(id.to_owned(),text)]);
  let stats:serde_json::Value=serde_json::from_str(&sh.stats).unwrap();
  assert!(stats["network"].as_u64().unwrap()+stats["cosmetic"].as_u64().unwrap()>0,"{id}: no native rules accepted");
  println!("{id}: {} network, {} cosmetic, {} unsupported",stats["network"],stats["cosmetic"],stats["unsupported"]);
  checked+=1;
 }
 assert_eq!(checked,25); println!("{checked} ABP subscriptions compiled individually");
}
