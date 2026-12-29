import type {Station, LinkType} from './stations'
export type SourceTag = LinkType
export function sourcesFor(st:Station):string[]{return st.links.map(x=>x[0])}
export function sourceEntries(st:Station){return st.links.map(([url,tag])=>({url,tag}))}
export const TAG_LABEL:Record<SourceTag,string> = {official:'Official',directory:'Listed','zeno.fm':'Zeno.FM'}
