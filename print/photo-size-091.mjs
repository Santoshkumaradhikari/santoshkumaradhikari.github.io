// Physical image size is user-selected; 96 PPI is an assumption, not measured metadata.
export const DEFAULT_PHOTO_PPI=96;
export function photoPageSize(w,h,ppi=DEFAULT_PHOTO_PPI){
 if(![w,h,ppi].every(Number.isFinite)||w<1||h<1||ppi<24||ppi>1200)throw Error('Enter intended photo density between 24 and 1200 PPI.');
 return {w:w*72/ppi,h:h*72/ppi};
}
