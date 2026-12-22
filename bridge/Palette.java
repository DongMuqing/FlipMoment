package cn.shike.flipmoment;

import android.graphics.Color;

final class Palette {
    final String name;
    boolean trio(){return this!=SETTINGS && java.util.Arrays.asList(all).indexOf(this)>=10;}
    int third(){return digits==bg||digits==face?accent:digits;}
    final int bg,face,digits,text,accent;
    static final Palette SETTINGS=new Palette("设置",0xffffff,0xf2f4f8,0x16191f,0x265fc1);
    static final Palette[] all={
        new Palette("经典黑",0x000000,0x313131,0xffffff,0x9bd8ff),
        new Palette("暖瓷白",0xffffff,0xf9f6ef,0x101010,0x275fc6),
        new Palette("松林",0x285940,0xe3f4e8,0x367358,0xb1edc7),
        new Palette("晴空",0x94bae9,0xf4faff,0x315f92,0x163d70),
        new Palette("柠檬糖",0xf8c95f,0xfff2cd,0x564028,0x5d3c04),
        new Palette("海湾",0x246974,0xe0f4f5,0x186777,0xb5f2f1),
        new Palette("桃粉",0xf49bb0,0xfff0f3,0x9e435d,0x6f203c),
        new Palette("紫藤",0xc9b7da,0xf4edfc,0x665189,0x462d68),
        new Palette("落橙",0xffa763,0xfff1e2,0x9b461a,0x6b2c05),
        new Palette("夜航",0x0c192a,0x21344c,0xd6eaff,0xa7cffe),
        // Keep old indices stable. Each trio follows the swatches in the supplied reference.
        new Palette("雾蓝暮粉",0x7094c0,0x333173,0xe8d3cf,0x333173),
        new Palette("钴蓝榛果",0x385a9e,0xd4d4d3,0x385a9e,0xa47d5a),
        new Palette("琥珀夜幕",0xa47d5a,0x333173,0xd4d4d3,0x333173),
        new Palette("蓝莓奶霜",0x385a9e,0xe8d3cf,0x385a9e,0xeaebeb),
        new Palette("靛蓝玫瑰",0x333173,0x7094c0,0x333173,0xcc6875),
        new Palette("瓷蓝樱粉",0x385a9e,0xeaebeb,0x385a9e,0xe8d3cf),
        new Palette("冰川薄雾",0xe3ecf4,0x7094c0,0x333173,0x333173),
        new Palette("海盐深蓝",0x7094c0,0x385a9e,0xe3ecf4,0x385a9e),
        new Palette("雪青蔷薇",0xe3ecf4,0x7094c0,0xe3ecf4,0xcc6875)
    };
    Palette(String n,int b,int f,int d,int a){
        name=n;bg=b|0xff000000;face=f|0xff000000;digits=d|0xff000000;accent=a|0xff000000;
        text=light(bg)||b==0x7094c0||b==0xa47d5a?0xff16191f:0xfff6f8fa;
    }
    static boolean light(int c){return Color.red(c)*299+Color.green(c)*587+Color.blue(c)*114>145000;}
    static Palette custom(int bg){
        boolean l=light(bg);
        return new Palette("自定",bg,mix(bg,l?0xfff0ede9:0xff4a5056,l?.56f:.44f),l?0x121619:0xffffff,l?0x172230:0xf5f8fc);
    }
    static int mix(int a,int b,float f){return Color.rgb(Math.round(Color.red(a)*(1-f)+Color.red(b)*f),Math.round(Color.green(a)*(1-f)+Color.green(b)*f),Math.round(Color.blue(a)*(1-f)+Color.blue(b)*f));}
}
