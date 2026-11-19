import { TestBed } from '@angular/core/testing';
import { mapInboundMessage } from './fleet-message.mapper';
import { FleetStore } from './fleet.store';

const TOPIC = 'fleet/org-1/vehicle/v1/telemetry';

describe('live telemetry input (adversarial)', () => {
  describe('mapInboundMessage', () => {
    it('drops telemetry with latitude outside [-90, 90]', () => {
      expect(
        mapInboundMessage({ topic: TOPIC, payload: { recordedAt: '2026-01-01T00:00:00Z', lat: 1000, lon: 0 } }),
      ).toBeUndefined();
    });

    it('drops telemetry with longitude outside [-180, 180]', () => {
      expect(
        mapInboundMessage({ topic: TOPIC, payload: { recordedAt: '2026-01-01T00:00:00Z', lat: 0, lon: -500 } }),
      ).toBeUndefined();
    });

    it('drops telemetry whose recordedAt is not a parseable instant', () => {
      expect(mapInboundMessage({ topic: TOPIC, payload: { recordedAt: 'not-a-date', lat: 1, lon: 1 } })).toBeUndefined();
    });

    it('drops an array payload', () => {
      expect(mapInboundMessage({ topic: TOPIC, payload: [] })).toBeUndefined();
    });

    it('drops a topic with extra levels', () => {
      expect(
        mapInboundMessage({
          topic: 'fleet/org-1/vehicle/v1/telemetry/x',
          payload: { recordedAt: '2026-01-01T00:00:00Z', lat: 1, lon: 1 },
        }),
      ).toBeUndefined();
    });

    it('does not let an HTML string become a vehicle id from the payload', () => {
      const update = mapInboundMessage({
        topic: TOPIC,
        payload: { vehicleId: '<img src=x onerror=alert(1)>', recordedAt: '2026-01-01T00:00:00Z', lat: 1, lon: 1 },
      });
      expect(update?.vehicleId).toBe('v1');
    });
  });

  describe('FleetStore monotonic guard', () => {
    let store: InstanceType<typeof FleetStore>;

    beforeEach(() => {
      TestBed.configureTestingModule({});
      store = TestBed.inject(FleetStore);
    });

    it('does not let an update with an unparseable recordedAt overwrite a valid newer position', () => {
      store.applyUpdate({ kind: 'telemetry', vehicleId: 'v1', recordedAt: '2026-01-01T00:00:10Z', lat: 1, lon: 1 });
      store.applyUpdate({ kind: 'telemetry', vehicleId: 'v1', recordedAt: 'garbage', lat: 50, lon: 50 });

      expect(store.vehicles().get('v1')).toEqual(expect.objectContaining({ lat: 1, lon: 1 }));
    });

    it('rejects an older update after a newer one', () => {
      store.applyUpdate({ kind: 'telemetry', vehicleId: 'v1', recordedAt: '2026-01-01T00:00:10Z', lat: 1, lon: 1 });
      store.applyUpdate({ kind: 'telemetry', vehicleId: 'v1', recordedAt: '2026-01-01T00:00:09.999Z', lat: 2, lon: 2 });

      expect(store.vehicles().get('v1')).toEqual(expect.objectContaining({ lat: 1, lon: 1 }));
    });
  });
});
