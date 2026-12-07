package vn.namtrinh.assistant.core;

/** Small arithmetic parser; supports + - * / and parentheses without eval. */
public final class ExpressionCalculator {
    private final String s; private int pos;
    private ExpressionCalculator(String s){this.s=s.replace(" ","").replace("×","*").replace("÷","/").replace(",",".");}
    public static Double evaluate(String s){try{ExpressionCalculator p=new ExpressionCalculator(s);double v=p.expr();if(p.pos!=p.s.length()||!Double.isFinite(v))return null;return v;}catch(Exception e){return null;}}
    private double expr(){double v=term();while(pos<s.length()){char c=s.charAt(pos);if(c!='+'&&c!='-')break;pos++;double r=term();v=c=='+'?v+r:v-r;}return v;}
    private double term(){double v=factor();while(pos<s.length()){char c=s.charAt(pos);if(c!='*'&&c!='/')break;pos++;double r=factor();if(c=='/'&&r==0)throw new ArithmeticException();v=c=='*'?v*r:v/r;}return v;}
    private double factor(){if(pos>=s.length())throw new IllegalArgumentException();char c=s.charAt(pos);if(c=='+'){pos++;return factor();}if(c=='-'){pos++;return -factor();}if(c=='('){pos++;double v=expr();if(pos>=s.length()||s.charAt(pos++)!=')')throw new IllegalArgumentException();return v;}int start=pos;while(pos<s.length()&&(Character.isDigit(s.charAt(pos))||s.charAt(pos)=='.'))pos++;if(start==pos)throw new IllegalArgumentException();return Double.parseDouble(s.substring(start,pos));}
}
