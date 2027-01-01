package com.marginallyclever.makelangelo.donatelloimpl.nodes.turtle;

import com.marginallyclever.makelangelo.turtle.Turtle;
import com.marginallyclever.makelangelo.turtle.TurtleJSON;
import com.marginallyclever.nodegraphcore.AbstractDAO4JSON;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Data Access Object for {@link Turtle}
 */
public class TurtleDAO4JSON extends AbstractDAO4JSON<Turtle> {
    public TurtleDAO4JSON() {
        super(Turtle.class);
    }

    @Override
    public Object toJSON(Object object) throws JSONException {
        return TurtleJSON.toJSON((Turtle)object);
    }

    @Override
    public Turtle fromJSON(Object object) throws JSONException {
        JSONObject json = (JSONObject)object;
        // older graphs saved every turtle as {}.
        if(json.isEmpty()) return new Turtle();
        return TurtleJSON.fromJSON(json);
    }
}
