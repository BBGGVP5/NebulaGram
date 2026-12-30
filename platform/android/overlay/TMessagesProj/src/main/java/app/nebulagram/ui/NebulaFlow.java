package app.nebulagram.ui;

/** Geometry in device coordinates. No animation clock or drawing dependencies. */
public final class NebulaFlow {
    public static final int DROP = 0, SOFT = 1, CASCADE = 2;
    public static float clamp(float x) { return Math.min(1, Math.max(0, x)); }
    public static float mix(float a, float b, float t) { return a + (b - a) * t; }

    // Closed form of a damped spring, sampled at the animator's actual frame time.
    public static float response(float t, int style) {
        if (t <= 0 || t >= 1) return clamp(t);
        if (style != DROP) return 1 - (float)Math.pow(1 - t, 3);
        double x = 22 * .365 * t;
        return (float)(1 - Math.exp(-.8 * x) * (Math.cos(.6 * x) + 4.0/3 * Math.sin(.6 * x)));
    }

    // Visible height; zero represents dismissal. velocity is positive upwards.
    public static float snap(float visible, float velocity, float low, float high, float density, boolean dismissible) {
        float mid = Math.max(low, high * .52f);
        float aim = visible + velocity * .16f;
        if (dismissible && (aim < low * .5f || velocity < -1400 * density && visible <= mid)) return 0;
        if (velocity > 950 * density) return high;
        if (velocity < -950 * density) return low;
        return aim < (low + mid) * .5f ? low : aim < (mid + high) * .5f ? mid : high;
    }

    // Rounded rectangle and the residual button share a smooth minimum. Trace
    // around a point in their intersection; never allocate a bitmap on a draw.
    static final class Neck {
        static final int COUNT = 112;
        final float[] xs = new float[COUNT], ys = new float[COUNT];
        private static final float[] dx = new float[COUNT], dy = new float[COUNT];
        static {
            for (int i = 0; i < COUNT; i++) {
                double a = 2 * Math.PI * i / COUNT;
                dx[i] = (float)Math.cos(a);
                dy[i] = (float)Math.sin(a);
            }
        }
        float left, top, right, bottom;
        private static float len(float x, float y) { return (float)Math.sqrt(x*x+y*y); }
        private static float limit(float x,float edge) { return Math.min(edge,Math.max(-edge,x)); }

        boolean trace(float cx, float cy, float hw, float hh, float radius,
                      float ax, float ay, float seed, float progress) {
            if (progress >= .82f || hw < 1 || hh < 1 || seed < 1) return false;
            float t = clamp(progress), q = clamp(t / .70f);
            float fade = clamp((.82f - t) / .32f);
            float r = Math.min(radius, Math.min(hw,hh));
            float button = seed * (1 - .34f * q) * fade;
            float neck = Math.max(.01f, 1.2f * seed * fade * clamp(t * 6));
            float bx = (ax-cx) * (1 - .37f*q), by = (ay-cy) * (1 - .37f*q);
            float ix = limit(bx,hw-r), iy = limit(by,hh-r);
            float dist = len(bx-ix,by-iy);
            if (dist + button + neck < r) return false;
            float u = Math.min(1, (r + button * .60f) / Math.max(.01f,dist));
            bx = mix(ix,bx,u);
            by = mix(iy,by,u);
            float v = Math.min(1, Math.max(0,r-button*.15f)/Math.max(.01f,dist*u));
            float ox = mix(ix,bx,v), oy = mix(iy,by,v);
            left = right = cx; top = bottom = cy;
            for (int i=0; i<COUNT; i++) {
                float lo=0, hi=2*(hw+hh+button+neck);
                // Bias samples towards the far corners of long menus.
                float x = dx[i]*hw, y = dy[i]*hh;
                float norm = len(x,y);
                x/=norm; y/=norm;
                for (int j=0; j<13; j++) {
                    float d = (lo+hi)*.5f, px=ox+x*d, py=oy+y*d;
                    float a = Math.abs(px)-hw+r, b = Math.abs(py)-hh+r;
                    float panel = len(Math.max(a,0),Math.max(b,0)) + Math.min(Math.max(a,b),0) - r;
                    float key = len(px-bx,py-by)-button;
                    float overlap = Math.max(0,neck-Math.abs(panel-key));
                    if (Math.min(panel,key)-overlap*overlap/(4*neck) <= 0) lo=d;
                    else hi=d;
                }
                xs[i]=cx+ox+x*lo; ys[i]=cy+oy+y*lo;
                left=Math.min(left,xs[i]); top=Math.min(top,ys[i]);
                right=Math.max(right,xs[i]); bottom=Math.max(bottom,ys[i]);
            }
            return true;
        }
    }
}
