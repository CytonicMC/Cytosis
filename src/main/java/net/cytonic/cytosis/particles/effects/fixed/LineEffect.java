package net.cytonic.cytosis.particles.effects.fixed;

import java.util.List;

import net.minestom.server.coordinate.Point;
import net.minestom.server.coordinate.Vec;

import net.cytonic.cytosis.particles.ParticleAudience;
import net.cytonic.cytosis.particles.util.ParticleSupplier;
import net.cytonic.cytosis.utils.Utils;

public class LineEffect extends StaticEffect {

    Point pos1;
    Point pos2;
    double density;
    ParticleSupplier supplier;
    List<Point> positions;

    public LineEffect(ParticleSupplier supplier, Point pos1, Point pos2, double density) {
        if (!Double.isFinite(density) || density <= 0) {
            throw new IllegalArgumentException("Density must be a positive finite number");
        }
        this.supplier = supplier;
        this.pos1 = pos1;
        this.pos2 = pos2;
        this.density = density;
        this.positions = computePositions();
    }

    private List<Point> computePositions() {
        double dist = pos1.distance(pos2);
        if (dist == 0) {
            return Utils.list(pos1);
        }
        int steps = Math.max(1, (int) Math.ceil(density * dist));
        double increment = dist / steps;
        List<Point> positions = Utils.list(pos1);
        Vec normalized = pos2.sub(pos1).asVec().normalize();
        for (int i = 1; i < steps; i++) {
            double t = i * increment;
            positions.add(pos1.add(normalized.mul(t)));
        }
        positions.add(pos2);
        return positions;
    }

    @Override
    public void play(ParticleAudience audience) {
        positions.forEach(p -> audience.sendGroupedPacket(supplier.get().getPacket(p)));
    }
}
