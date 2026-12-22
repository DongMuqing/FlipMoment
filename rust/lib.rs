#![no_std]
//! FlipMoment: Android-independent state machine, layout, animation and frosting.
//! Each Activity owns one direct, native-order buffer. Only the UI thread uses it.
use core::{ffi::c_void,mem,slice};
#[panic_handler] fn panic(_: &core::panic::PanicInfo) -> ! { loop {core::hint::spin_loop()} }

// Freestanding build: abort-only, no unwinding, heap, or C runtime dependencies.
#[no_mangle] pub extern "C" fn rust_eh_personality() {}
#[no_mangle] pub extern "C" fn fminf(x:f32,y:f32)->f32 {if x<y || y.is_nan(){x}else{y}}
#[no_mangle] pub extern "C" fn fmaxf(x:f32,y:f32)->f32 {if x>y || y.is_nan(){x}else{y}}
#[no_mangle] pub unsafe extern "C" fn memset(p:*mut u8,c:i32,n:usize)->*mut u8 {
    for i in 0..n {p.add(i).write_volatile(c as u8);}p
}
#[no_mangle] pub unsafe extern "C" fn memmove(p:*mut u8,q:*const u8,n:usize)->*mut u8 {
    for j in 0..n {let i=if p as usize>q as usize {n-1-j}else{j};p.add(i).write_volatile(q.add(i).read_volatile());}p
}
#[no_mangle] pub unsafe extern "C" fn memcpy(p:*mut u8,q:*const u8,n:usize)->*mut u8 {memmove(p,q,n)}

// Snapshot in slots 0..1512. The rest is transient and never saved.
const MODE:usize=0; const ORIGIN:usize=1; const BASE:usize=2; const BANK:usize=3;
const LAST:usize=4; const COUNT:usize=5; const LEN:usize=6; const BOOT:usize=7;
const WALL:usize=8; const HIDDEN:usize=9; const ROW:usize=12;
const BAR:usize=1512; const DEADLINE:usize=1513; const LIVE:usize=1514;
const TIME:usize=1515; const PREV:usize=1516; const FLIP:usize=1517; const PHASE:usize=1518;
const DELAY:usize=1519; const PAGE:usize=1520; const SHOW_DOCK:usize=1521; const OUT:usize=1522;
const GEOM:usize=1530; const PIXEL:usize=1600;
const MAGIC:i64=0x46524f535432;
const RUN:i64=1; const HOLD:i64=2;

fn elapsed(a:&[i64], now:i64)->i64 {
    if a[MODE]==RUN {a[BANK]+(now-a[BASE]).max(0)} else {a[BANK]}
}
fn reveal(a:&mut [i64],now:i64){a[BAR]=1;a[DEADLINE]=now+5000;}
fn update(a:&mut [i64],event:i32,now:i64,local:i64,epoch:i64,boot:i64,wide:bool){
    a[OUT]=0;
    match event {
        0=>{}, // refresh frame
        1=>{ // cold launch
            if a[11]!=MAGIC || !(0..=300).contains(&a[LEN]) || !(0..=2).contains(&a[MODE]) {
                a[..ROW+1500].fill(0);a[11]=MAGIC;
            }
            // A launch starts idle, including upgrades from snapshots with an active timer.
            // Keep LEN, the split rows, and the user's dock visibility preference.
            a[..LEN].fill(0);
            a[BOOT..HIDDEN].fill(0);
            a[PAGE]=0; a[TIME]=-1;reveal(a,now);
        },
        2=>{if a[BAR]==0 {reveal(a,now)}else{a[BAR]=0;}},
        3=>{a[HIDDEN]^=1;reveal(a,now);},
        4=>{ // start a new session, preserve history
            a[MODE]=RUN;a[ORIGIN]=local;a[BASE]=now;a[BANK]=0;a[LAST]=0;a[COUNT]=0;
            a[BOOT]=boot;a[WALL]=epoch-now;
        },
        5 if a[MODE]==RUN=>{
            let total=elapsed(a,now);
            if total>=a[LAST] {
                let end=ROW+5*(a[LEN] as usize).min(299);
                a.copy_within(ROW..end,ROW+5);
                a[COUNT]+=1;a[LEN]=(a[LEN]+1).min(300);
                a[ROW]=a[ORIGIN];a[ROW+1]=local;a[ROW+2]=total-a[LAST];a[ROW+3]=total;a[ROW+4]=a[COUNT];a[LAST]=total;
            }
        },
        6 if a[MODE]!=0=>{
            if a[MODE]==RUN {a[BANK]=elapsed(a,now).max(a[LAST]);a[MODE]=HOLD;}
            else {a[BASE]=now;a[BOOT]=boot;a[WALL]=epoch-now;a[MODE]=RUN;}
        },
        7=>{a[..9].fill(0);a[ROW..ROW+1500].fill(0);a[PAGE]=0;reveal(a,now);},
        8=>{a[OUT]=if wide{7}else{6};reveal(a,now);},
        9..=11=>{a[PAGE]=(event-8) as i64;},
        12=>{a[PAGE]=0;reveal(a,now);},
        13=>{a[PAGE]=if a[PAGE]>=3 {2}else{0};reveal(a,now);},
        14=>{reveal(a,now);a[TIME]=-1;},
        15=>{a[PAGE]=4;}, // wallpaper album
        16|17=>reveal(a,now), // keep +/- available during repeated taps
        _=>{}
    }
    if now>=a[DEADLINE] {a[BAR]=0;}
    // Only the explicit dock switch can hide readings and timing controls.
    a[SHOW_DOCK]=i64::from(a[HIDDEN]==0);
    a[LIVE]=elapsed(a,now);
    let seconds=local.div_euclid(1000);
    if seconds!=a[TIME] {
        a[PREV]=a[TIME];a[TIME]=seconds;
        a[FLIP]=if seconds==a[PREV]+1 && a[PREV]>=0 {now-local.rem_euclid(1000)}else{now-400};
    }
    let t=(now-a[FLIP]).clamp(0,360);
    a[PHASE]=t*t*(1080-2*t)*10000/(360*360*360);
    let mut delay=1000-local.rem_euclid(1000);
    if t<360 {delay=delay.min(16);}
    if a[MODE]==RUN && a[SHOW_DOCK]==1 {delay=delay.min(32);}
    if a[BAR]==1 {delay=delay.min(a[DEADLINE]-now);}
    // The playlist runs independently of the timer and the toolbar timeout.
    const SIZE:usize=1550;const SECS:usize=1551;const INDEX:usize=1552;const NEXT:usize=1553;
    let count=a[SIZE].clamp(0,30);
    if count<=1 {a[INDEX]=0;a[NEXT]=0;}
    else if a[PAGE]!=0 {a[NEXT]=0;}
    else {
        let interval=a[SECS].clamp(1,86400)*1000;
        a[INDEX]=a[INDEX].rem_euclid(count);
        if event==14 || a[NEXT]==0 {a[NEXT]=now+interval;}
        if now>=a[NEXT] {
            let steps=1+(now-a[NEXT])/interval;
            a[INDEX]=(a[INDEX]+steps)%count;a[NEXT]+=steps*interval;
        }
        delay=delay.min(a[NEXT]-now);
    }
    a[DELAY]=delay.max(1);
}

// Device independent positions, held in hundredths of a dp.
fn layout(a:&mut[i64],w:f32,h:f32){
    let s=(w.min(h)/610.).clamp(1.,1.32);
    let pad=(w*0.025).min(24.*s);let gap=(w*0.015).min(24.*s);
    let bar=(48.*s).min(w/5.1).min((h-176.).max(64.)/2.);let top=((h-310.)*0.04).clamp(0.,18.*s);
    let controls=a[BAR]!=0;let dock=a[SHOW_DOCK]!=0;let active=a[MODE]!=0;
    let compact=w>=540.*s && w>h;
    let button=(h*0.085).clamp(48.,58.*s);
    let space=(w*0.058).min(26.*s);
    let group=button*3.+space*2.;
    let dh=if !dock {0.} else if !active || compact {button+20.*s} else {button+if a[COUNT]>0 {86.*s}else{62.*s}};
    let dw=if active {(w-2.*pad).min(if compact {760.*s}else{456.*s})}else{group+34.*s};
    let bottom=(h*0.055).clamp(7.,52.*s);
    let dy=h-bottom-dh;
    let tools=bar.min((w-1.28*pad)/7.);
    let stacked=w-pad*1.64-7.*tools<195.*s;
    let lo=top+bar+4.*s+if stacked && (controls || h>=400.) {tools+4.*s}else{0.};
    let hi=dy-(h*0.036).min(28.*s);
    let available=if dock {(hi-lo).max(14.)} else {(h-2.*lo).max(14.)};
    let width=((w-gap*4.)/3.).min(available*1.52);
    let height=(width*if h>w*1.1 {1.35}else{1.}).min(available);
    let x=(w-3.*width-2.*gap)/2.;
    let y=if dock {lo+(available-height)*0.48}else{(h-height)/2.};
    let bx=if active&&compact {(w+dw)*0.5-group-16.*s}else{(w-group)*0.5};
    let by=dy+dh-button-10.*s;
    let tw=if compact {dw-group-34.*s}else{dw};
    let th=if !compact {dh-button-14.*s}else{dh};
    for (i,v) in [s,pad,gap,bar,top,width,height,x,y,dw,dh,dy,button,space,bx,by,tw,th].iter().enumerate(){a[GEOM+i]=(*v*100.+0.5) as i64;}
}

// Rasterise a soft aurora on a small grid, then apply a separable box blur.
// Android samples the blurred layer through the clock and timer masks.
fn scene(a:&mut[i64],bg:u32,accent:u32,light:bool){
    const W:usize=128;const H:usize=96;const N:usize=W*H;
    let pixels=unsafe {slice::from_raw_parts_mut(a.as_mut_ptr().add(PIXEL) as *mut u32,N*3)};
    for y in 0..H {for x in 0..W {
        let u=x as f32/W as f32;let v=y as f32/H as f32;
        let halo=|x:f32,y:f32,r:f32| {let k=((u-x)*(u-x)+(v-y)*(v-y))/r;let b=(1.-k).max(0.);b*b};
        let left=halo(0.16,0.28,0.33);let right=halo(0.92,0.86,0.35);let ridge=halo(0.63,0.41,0.095);
        let f=if light {0.12}else{0.22};
        let mut result=0xff000000;
        for j in [0,8,16]{
            let c=((bg>>j)&255) as f32;let d=((accent>>j)&255) as f32;
            let e=if light { [199.,171.,201.][j/8] }else{[219.,116.,139.][j/8]};
            let t=c+(d-c)*f*left+(e-c)*f*right+(d-c)*0.09*ridge;
            result|=(t.clamp(0.,255.) as u32)<<j;
        }
        pixels[y*W+x]=result;
    }}
    blur_grid(pixels,9,9);
}
fn blur_grid(pixels:&mut[u32],rx:i32,ry:i32){
    const W:usize=128;const H:usize=96;const N:usize=W*H;
    for pass in 0..2 {for y in 0..H {for x in 0..W {
        let mut rb=0;let mut green=0;
        let radius=if pass==0 {rx}else{ry};let n=(2*radius+1) as u32;
        for k in -radius..=radius {
            let i=if pass==0 {y*W+(x as i32+k).clamp(0,127) as usize}else{(y as i32+k).clamp(0,95) as usize*W+x};
            let p=pixels[pass*N+i];rb+=p&0xff00ff;green+=p&0xff00;
        }
        pixels[(pass+1)*N+y*W+x]=0xff000000|((rb>>16)/n<<16)|((rb&65535)/n)|((green/n)&0xff00);
    }}}
}

// Java passes the direct buffer only for the lifetime of this synchronous call.
#[no_mangle]
pub unsafe extern "system" fn Java_cn_shike_flipmoment_Engine_step(env:*const *const *const c_void,_class:*mut c_void,obj:*mut c_void,event:i32,now:i64,local:i64,epoch:i64,boot:i64,w:f32,h:f32)->i32 {
    type Env=*const *const *const c_void;
    let addr:unsafe extern "system" fn(Env,*mut c_void)->*mut i64=mem::transmute(*(*env).add(230));
    let size:unsafe extern "system" fn(Env,*mut c_void)->i64=mem::transmute(*(*env).add(231));
    if size(env,obj)<163840 {return -1;}
    let ptr=addr(env,obj);if ptr.is_null() || ptr as usize%8!=0 {return -1;}
    let a=slice::from_raw_parts_mut(ptr,20480);
    if event==20 {scene(a,now as u32,local as u32,epoch!=0);return 0;}
    if event==21 {
        let pixels=slice::from_raw_parts_mut(a.as_mut_ptr().add(PIXEL) as *mut u32,128*96*3);
        // Equal optical radius on both axes, regardless of the screen aspect ratio.
        let strength=now.clamp(0,100) as f32/100.;
        let radius=0.052*strength*strength*w.min(h);
        let rx=(radius*128./w.max(1.)+0.5).clamp(0.,7.) as i32;
        let ry=(radius*96./h.max(1.)+0.5).clamp(0.,5.) as i32;
        blur_grid(pixels,rx,ry);return 0;
    }
    update(a,event,now,local,epoch,boot,w>=h);layout(a,w,h);a[OUT] as i32
}
