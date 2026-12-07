package vn.namtrinh.assistant.agent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Explicit, inspectable plan for a multi-step user request. */
public final class AgentPlan {
    public enum Kind { OPEN_APP, READ_SCREEN, CLICK_TEXT, TYPE_TEXT, SCROLL_DOWN, SCROLL_UP, BACK, HOME, SEARCH_WEB, SPEAK, WAIT_AND_VERIFY }
    public static final class Step {
        public final Kind kind; public final String argument; public final String description;
        public Step(Kind k,String a,String d){kind=k;argument=a==null?"":a;description=d==null?"":d;}
    }
    private final String goal; private final List<Step> steps=new ArrayList<>();
    public AgentPlan(String goal){this.goal=goal;}
    public AgentPlan add(Kind k,String arg,String description){steps.add(new Step(k,arg,description));return this;}
    public String getGoal(){return goal;} public List<Step> getSteps(){return Collections.unmodifiableList(steps);}
    public boolean isEmpty(){return steps.isEmpty();}
}
