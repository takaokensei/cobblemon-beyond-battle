"""Resolve the winding of a quad cut from a rigid box."""


def inward_face(a, b, d, face_center, box_center):
    # A sheet has no interior. Preserve its authored front even if mirrored.
    return (b - a).cross(d - a).dot(face_center - box_center) < 0
