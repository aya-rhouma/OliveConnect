[
  {
    v: 2,
    key: {
      _id: 1
    },
    name: '_id_'
  },
  {
    v: 2,
    key: {
      code: 1
    },
    name: 'uq_alerts_code',
    unique: true
  },
  {
    v: 2,
    key: {
      location: '2dsphere'
    },
    name: 'geo_alerts_location',
    '2dsphereIndexVersion': 4
  },
  {
    v: 2,
    key: {
      farmerId: 1,
      createdAt: -1
    },
    name: 'ix_alerts_farmer_date'
  },
  {
    v: 2,
    key: {
      status: 1,
      severity: -1,
      createdAt: -1
    },
    name: 'ix_alerts_status_sev_date'
  },
  {
    v: 2,
    key: {
      orchardId: 1
    },
    name: 'ix_alerts_orchardId'
  },
  {
    v: 2,
    key: {
      createdAt: -1
    },
    name: 'ix_alerts_createdAt'
  },
  {
    v: 2,
    key: {
      status: 1,
      createdAt: -1
    },
    name: 'ix_alerts_status_createdAt'
  }
]