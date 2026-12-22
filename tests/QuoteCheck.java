package cn.shike.flipmoment;
public final class QuoteCheck {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        String good="{\"ok\":true,\"code\":200,\"data\":{\"zh\":\"  今夜  星光。 \",\"en\":\"stars\"}}";
        check("今夜 星光。".equals(Quote.parse(good)));
        check(Quote.parse(good.replace("true","false"))==null);
        check(Quote.parse(good.replace("200","500"))==null);
        check(Quote.parse(good.replace("zh","other"))==null);
        check(Quote.parse(good.replace("今夜  星光。","<html>"))==null);
        check(Quote.parse("not JSON")==null);
        System.out.println("Quote parser passed");
        if(args.length>0){String s=Quote.get();check(s!=null&&!s.isEmpty());System.out.println("HTTPS data.zh length: "+s.length());}
    }
}
